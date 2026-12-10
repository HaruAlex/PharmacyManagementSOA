package repositories;

import models.stockTransfers.ReceiveTransferRequest;
import models.stockTransfers.ReceiveTransferResponse;
import services.StockLedgerService;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;

@Singleton
public class StockTransferReceiveRepository {

    private final StockTransferRepository transferRepository;

    @Inject
    public StockTransferReceiveRepository(StockTransferRepository transferRepository) {
        this.transferRepository = transferRepository;
    }

    public ReceiveTransferResponse recordReceiptDiscrepancy(
            int branchId,
            long transferId,
            int userId,
            ReceiveTransferRequest request,
            StockLedgerService ledgerService
    ) throws SQLException {
        try (Connection conn = transferRepository.getDatabase().getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                TransferHeader header = lockAndLoadHeader(conn, transferId);
                if (header == null) {
                    throw new NoSuchElementException("Không tìm thấy phiếu chuyển kho với id = " + transferId);
                }
                if (header.targetBranchId != branchId) {
                    throw new IllegalArgumentException(
                            "Phiếu chuyển kho #" + transferId + " không thuộc chi nhánh nhận X-Branch-Id = " + branchId
                    );
                }
                if (!"IN_TRANSIT".equalsIgnoreCase(header.status)) {
                    throw new IllegalStateException(
                            "Chỉ có thể nhận phiếu ở trạng thái IN_TRANSIT (hiện tại: " + header.status + ")"
                    );
                }

                Map<Long, TransferLine> linesById = loadTransferLines(conn, transferId, header.sourceBranchId);
                if (linesById.isEmpty()) {
                    throw new IllegalStateException("Phiếu chuyển kho #" + transferId + " không có dòng chi tiết");
                }

                Map<String, TransferLine> linesBySourceLot = new HashMap<>();
                for (TransferLine line : linesById.values()) {
                    String key = line.drugId + ":" + line.sourceLotId;
                    if (linesBySourceLot.put(key, line) != null) {
                        throw new IllegalStateException("Phiếu chuyển kho có dòng thuốc/lô bị trùng: " + key);
                    }
                }

                ReceiveTransferResponse response = new ReceiveTransferResponse();
                response.transferId = header.id;
                response.transferCode = header.transferCode;
                response.sourceBranchId = header.sourceBranchId;
                response.targetBranchId = header.targetBranchId;
                response.note = request.note == null ? header.note : request.note.trim();

                Set<Long> processedLines = new HashSet<>();
                boolean anyDiscrepancy = false;
                for (ReceiveTransferRequest.ItemDiscrepancy item : request.items) {
                    TransferLine line = resolveLine(item, linesById, linesBySourceLot);
                    if (!processedLines.add(line.id)) {
                        throw new IllegalArgumentException("Dòng chuyển kho bị gửi lặp lại: " + line.id);
                    }

                    int received = item.receivedQuantity;
                    int missing = item.missingQuantity;
                    int damaged = item.damagedQuantity;
                    if ((long) received + missing + damaged != line.sentQuantity) {
                        throw new IllegalArgumentException(
                                "Tổng số thực nhận, thiếu và hỏng phải bằng số lượng chuyển cho transferItemId=" + line.id
                        );
                    }
                    if (missing > 0 || damaged > 0) {
                        anyDiscrepancy = true;
                    }
                    String reason = item.reason == null ? null : item.reason.trim();
                    if ((missing > 0 || damaged > 0) && (reason == null || reason.isBlank())) {
                        throw new IllegalArgumentException("Bắt buộc nhập lý do cho số lượng thiếu hoặc hỏng");
                    }

                    Long targetLotId = null;
                    BigDecimal targetBalance = null;
                    if (received > 0) {
                        targetLotId = getOrCreateTargetLot(conn, header.targetBranchId, line);
                        targetBalance = addTargetStock(conn, targetLotId, received);
                        ledgerService.recordMovement(
                                conn,
                                header.targetBranchId,
                                line.drugId,
                                Math.toIntExact(targetLotId),
                                "TRANSFER_IN",
                                BigDecimal.valueOf(received),
                                targetBalance,
                                line.unitCost,
                                "TRANSFER",
                                transferId,
                                header.transferCode,
                                buildLedgerNote(header.transferCode, received, missing, damaged),
                                userId
                        );
                    }

                    updateTransferLine(conn, line.id, transferId, received, missing, damaged, reason, targetLotId);

                    ReceiveTransferResponse.ReceivedItemSummary summary =
                            new ReceiveTransferResponse.ReceivedItemSummary();
                    summary.transferItemId = line.id;
                    summary.drugId = line.drugId;
                    summary.lotId = Math.toIntExact(line.sourceLotId);
                    summary.lotNumber = line.lotNumber;
                    summary.transferredQuantity = line.sentQuantity;
                    summary.receivedQuantity = received;
                    summary.missingQuantity = missing;
                    summary.damagedQuantity = damaged;
                    summary.targetLotId = targetLotId;
                    summary.reason = reason;
                    summary.targetBalanceAfter = targetBalance == null ? null : targetBalance.intValueExact();
                    response.items.add(summary);
                }

                if (processedLines.size() != linesById.size()) {
                    throw new IllegalArgumentException("Phải ghi nhận nhận hàng cho tất cả dòng của phiếu chuyển kho");
                }

                String updateHeaderSql = "UPDATE inventory.StockTransfers " +
                        "SET Status = 'RECEIVED', ReceivedAt = SYSDATETIME(), Note = COALESCE(?, Note) " +
                        "WHERE TransferId = ? AND Status = 'IN_TRANSIT'";
                try (PreparedStatement ps = conn.prepareStatement(updateHeaderSql)) {
                    ps.setString(1, response.note);
                    ps.setLong(2, transferId);
                    if (ps.executeUpdate() != 1) {
                        throw new IllegalStateException("Phiếu chuyển kho đã được nhận hoặc thay đổi trạng thái");
                    }
                }

                response.status = "RECEIVED";
                response.hasDiscrepancy = anyDiscrepancy;
                conn.commit();
                conn.setAutoCommit(previousAutoCommit);
                return response;
            } catch (Exception ex) {
                try {
                    conn.rollback();
                    conn.setAutoCommit(previousAutoCommit);
                } catch (SQLException rollbackException) {
                    ex.addSuppressed(rollbackException);
                }
                if (ex instanceof RuntimeException) {
                    throw (RuntimeException) ex;
                }
                if (ex instanceof SQLException) {
                    throw (SQLException) ex;
                }
                throw new RuntimeException("Lỗi khi ghi nhận nhận hàng chuyển kho", ex);
            }
        }
    }

    private TransferHeader lockAndLoadHeader(Connection conn, long transferId) throws SQLException {
        String sql = "SELECT TransferId, TransferCode, FromBranchId, ToBranchId, Status, Note " +
                "FROM inventory.StockTransfers WITH (UPDLOCK, HOLDLOCK) WHERE TransferId = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, transferId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                TransferHeader header = new TransferHeader();
                header.id = rs.getLong("TransferId");
                header.transferCode = rs.getString("TransferCode");
                header.sourceBranchId = rs.getInt("FromBranchId");
                header.targetBranchId = rs.getInt("ToBranchId");
                header.status = rs.getString("Status");
                header.note = rs.getString("Note");
                return header;
            }
        }
    }

    private Map<Long, TransferLine> loadTransferLines(
            Connection conn,
            long transferId,
            int sourceBranchId
    ) throws SQLException {
        String sql = "SELECT d.TransferDetailId, d.FromLotId, d.QuantitySent, l.DrugId, l.LotNumber, " +
                "l.ManufactureDate, l.ExpiryDate, l.UnitCostBase " +
                "FROM inventory.StockTransferDetails d WITH (UPDLOCK, HOLDLOCK) " +
                "JOIN inventory.DrugLots l ON l.LotId = d.FromLotId " +
                "WHERE d.TransferId = ? AND l.BranchId = ?";
        Map<Long, TransferLine> lines = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, transferId);
            ps.setInt(2, sourceBranchId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    TransferLine line = new TransferLine();
                    line.id = rs.getLong("TransferDetailId");
                    line.sourceLotId = rs.getLong("FromLotId");
                    line.sentQuantity = rs.getBigDecimal("QuantitySent").intValueExact();
                    line.drugId = rs.getInt("DrugId");
                    line.lotNumber = rs.getString("LotNumber");
                    Date manufactureDate = rs.getDate("ManufactureDate");
                    line.manufactureDate = manufactureDate == null ? null : manufactureDate.toLocalDate();
                    line.expiryDate = rs.getDate("ExpiryDate").toLocalDate();
                    line.unitCost = rs.getBigDecimal("UnitCostBase");
                    lines.put(line.id, line);
                }
            }
        }
        return lines;
    }

    private TransferLine resolveLine(
            ReceiveTransferRequest.ItemDiscrepancy item,
            Map<Long, TransferLine> linesById,
            Map<String, TransferLine> linesBySourceLot
    ) {
        TransferLine line = item.transferItemId == null
                ? linesBySourceLot.get(item.drugId + ":" + item.lotId)
                : linesById.get(item.transferItemId);
        if (line == null || line.drugId != item.drugId || line.sourceLotId != item.lotId) {
            throw new IllegalArgumentException(
                    "Dòng thuốc/lô không thuộc phiếu chuyển kho (drugId=" + item.drugId + ", lotId=" + item.lotId + ")"
            );
        }
        return line;
    }

    private long getOrCreateTargetLot(Connection conn, int targetBranchId, TransferLine line) throws SQLException {
        String findSql = "SELECT LotId, ManufactureDate, ExpiryDate, UnitCostBase, IsBlocked " +
                "FROM inventory.DrugLots WITH (UPDLOCK, HOLDLOCK) " +
                "WHERE BranchId = ? AND DrugId = ? AND LotNumber = ?";
        try (PreparedStatement ps = conn.prepareStatement(findSql)) {
            ps.setInt(1, targetBranchId);
            ps.setInt(2, line.drugId);
            ps.setString(3, line.lotNumber);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Date manufactureDate = rs.getDate("ManufactureDate");
                    Date expiryDate = rs.getDate("ExpiryDate");
                    BigDecimal unitCost = rs.getBigDecimal("UnitCostBase");
                    boolean blocked = rs.getBoolean("IsBlocked");
                    if (!Objects.equals(line.manufactureDate, manufactureDate == null ? null : manufactureDate.toLocalDate())
                            || !Objects.equals(line.expiryDate, expiryDate == null ? null : expiryDate.toLocalDate())
                            || line.unitCost.compareTo(unitCost) != 0 || blocked) {
                        throw new IllegalStateException(
                                "Lô cùng mã tại chi nhánh nhận có thông tin không khớp hoặc đang bị khóa: " + line.lotNumber
                        );
                    }
                    return rs.getLong("LotId");
                }
            }
        }

        String insertSql = "INSERT INTO inventory.DrugLots " +
                "(BranchId, DrugId, PurchaseReceiptDetailId, LotNumber, ManufactureDate, ExpiryDate, " +
                "UnitCostBase, ReceivedAt, IsBlocked) VALUES (?, ?, NULL, ?, ?, ?, ?, SYSDATETIME(), 0)";
        try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, targetBranchId);
            ps.setInt(2, line.drugId);
            ps.setString(3, line.lotNumber);
            if (line.manufactureDate == null) {
                ps.setNull(4, Types.DATE);
            } else {
                ps.setDate(4, Date.valueOf(line.manufactureDate));
            }
            ps.setDate(5, Date.valueOf(line.expiryDate));
            ps.setBigDecimal(6, line.unitCost);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Không lấy được LotId tại chi nhánh nhận");
                }
                return keys.getLong(1);
            }
        }
    }

    private BigDecimal addTargetStock(Connection conn, long targetLotId, int received) throws SQLException {
        String updateSql = "UPDATE inventory.StockByLot WITH (UPDLOCK, ROWLOCK) " +
                "SET QuantityBase = QuantityBase + ?, UpdatedAt = SYSDATETIME() WHERE LotId = ?";
        try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
            ps.setBigDecimal(1, BigDecimal.valueOf(received));
            ps.setLong(2, targetLotId);
            if (ps.executeUpdate() == 0) {
                String insertSql = "INSERT INTO inventory.StockByLot (LotId, QuantityBase) VALUES (?, ?)";
                try (PreparedStatement insert = conn.prepareStatement(insertSql)) {
                    insert.setLong(1, targetLotId);
                    insert.setBigDecimal(2, BigDecimal.valueOf(received));
                    insert.executeUpdate();
                }
            }
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT QuantityBase FROM inventory.StockByLot WHERE LotId = ?")) {
            ps.setLong(1, targetLotId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Không đọc lại được tồn lô tại chi nhánh nhận");
                }
                return rs.getBigDecimal("QuantityBase");
            }
        }
    }

    private void updateTransferLine(
            Connection conn,
            long transferDetailId,
            long transferId,
            int received,
            int missing,
            int damaged,
            String reason,
            Long targetLotId
    ) throws SQLException {
        String sql = "UPDATE inventory.StockTransferDetails " +
                "SET QuantityReceived = ?, QuantityMissing = ?, QuantityDamaged = ?, " +
                "DiscrepancyReason = ?, ToLotId = ? WHERE TransferDetailId = ? AND TransferId = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, BigDecimal.valueOf(received));
            ps.setBigDecimal(2, BigDecimal.valueOf(missing));
            ps.setBigDecimal(3, BigDecimal.valueOf(damaged));
            ps.setString(4, reason);
            if (targetLotId == null) {
                ps.setNull(5, Types.BIGINT);
            } else {
                ps.setLong(5, targetLotId);
            }
            ps.setLong(6, transferDetailId);
            ps.setLong(7, transferId);
            if (ps.executeUpdate() != 1) {
                throw new SQLException("Không cập nhật được dòng nhận hàng " + transferDetailId);
            }
        }
    }

    private String buildLedgerNote(String code, int received, int missing, int damaged) {
        StringBuilder note = new StringBuilder("Nhận chuyển kho ").append(code)
                .append(" (thực nhận=").append(received);
        if (missing > 0) {
            note.append(", thiếu=").append(missing);
        }
        if (damaged > 0) {
            note.append(", hỏng=").append(damaged);
        }
        return note.append(')').toString();
    }

    private static final class TransferHeader {
        private long id;
        private String transferCode;
        private int sourceBranchId;
        private int targetBranchId;
        private String status;
        private String note;
    }

    private static final class TransferLine {
        private long id;
        private long sourceLotId;
        private int drugId;
        private String lotNumber;
        private LocalDate manufactureDate;
        private LocalDate expiryDate;
        private BigDecimal unitCost;
        private int sentQuantity;
    }
}
