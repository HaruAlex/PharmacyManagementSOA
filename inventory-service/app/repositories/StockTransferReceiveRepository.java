package repositories;

import models.stockTransfers.ReceiveTransferRequest;
import models.stockTransfers.ReceiveTransferResponse;
import services.StockLedgerService;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.*;
import java.util.*;

/**
 * Repository cập nhật kết quả nhận hàng chuyển kho (số thực nhận, thiếu/hỏng, lý do)
 * trên inventory.StockTransfers, StockTransferDetails, DrugLots, StockByLot và StockLedger.
 */
@Singleton
public class StockTransferReceiveRepository {

    private final StockTransferRepository transferRepository;

    @Inject
    public StockTransferReceiveRepository(StockTransferRepository transferRepository) {
        this.transferRepository = transferRepository;
    }

    /**
     * Thực thi ghi nhận nhận hàng và chênh lệch trong cùng một Connection/Transaction.
     */
    public ReceiveTransferResponse recordReceiptDiscrepancy(
            int branchId,
            long transferId,
            int userId,
            ReceiveTransferRequest request,
            StockLedgerService ledgerService
    ) throws SQLException {
        try (Connection conn = transferRepository.getDatabase().getConnection()) {
            boolean prevAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                // 1. Đọc thông tin phiếu chuyển kho và kiểm tra chi nhánh nhận + trạng thái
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
                            "Chỉ có thể nhận phiếu chuyển kho đang IN_TRANSIT (hiện tại: " + header.status + ")"
                    );
                }

                // 2. Đọc các dòng chi tiết của phiếu chuyển kho để đối chiếu số lượng chuyển
                Map<String, TransferLine> expectedLines = loadTransferLines(conn, transferId);
                if (expectedLines.isEmpty()) {
                    throw new IllegalStateException("Phiếu chuyển kho #" + transferId + " không có dòng chi tiết");
                }

                ReceiveTransferResponse response = new ReceiveTransferResponse();
                response.transferId = header.id;
                response.transferCode = header.transferCode;
                response.sourceBranchId = header.sourceBranchId;
                response.targetBranchId = header.targetBranchId;
                response.note = request.note != null ? request.note : header.note;

                boolean anyDiscrepancy = false;

                if (request.items.size() != expectedLines.size()) {
                    throw new IllegalArgumentException("Phải ghi nhận đầy đủ mọi dòng của phiếu chuyển kho");
                }

                Set<Long> processedLineIds = new HashSet<>();
                String updateLineSql = "UPDATE inventory.StockTransferDetails " +
                        "SET QuantityReceived = ?, QuantityMissing = ?, QuantityDamaged = ?, " +
                        "DiscrepancyReason = ?, ToLotId = ? " +
                        "WHERE TransferDetailId = ? AND TransferId = ?";

                try (PreparedStatement linePs = conn.prepareStatement(updateLineSql)) {
                    for (ReceiveTransferRequest.ItemDiscrepancy item : request.items) {
                        String key = item.drugId + ":" + item.lotId;
                        TransferLine line = item.transferItemId != null
                                ? expectedLines.values().stream()
                                        .filter(candidate -> candidate.id == item.transferItemId)
                                        .findFirst().orElse(null)
                                : expectedLines.get(key);
                        if (line == null) {
                            throw new IllegalArgumentException(
                                    "Dòng thuốc/lô (drugId=" + item.drugId + ", lotId=" + item.lotId +
                                            ") không tồn tại trong phiếu chuyển kho #" + transferId
                            );
                        }
                        if (!processedLineIds.add(line.id)) {
                            throw new IllegalArgumentException("Một dòng chuyển kho chỉ được nhận một lần");
                        }
                        if (item.drugId == null || item.lotId == null
                                || item.drugId != line.drugId || item.lotId != line.fromLotId) {
                            throw new IllegalArgumentException(
                                    "Thông tin thuốc/lô không khớp dòng chuyển kho #" + line.id);
                        }

                        int received = item.receivedQuantity;
                        int missing = item.missingQuantity;
                        int damaged = item.damagedQuantity;
                        int totalAccounted;
                        try {
                            totalAccounted = Math.addExact(Math.addExact(received, missing), damaged);
                        } catch (ArithmeticException overflow) {
                            throw new IllegalArgumentException("Tổng số lượng nhận bị vượt giới hạn", overflow);
                        }

                        // Tổng số thực nhận + thiếu + hỏng phải khớp số lượng chuyển của dòng
                        if (totalAccounted != line.transferredQuantity) {
                            throw new IllegalArgumentException(
                                    "Tổng số thực nhận (" + received + ") + thiếu (" + missing + ") + hỏng (" + damaged +
                                            ") phải bằng số lượng chuyển (" + line.transferredQuantity + ") cho lotId=" + item.lotId
                            );
                        }

                        boolean itemDiscrepancy = missing > 0 || damaged > 0;
                        if (itemDiscrepancy) {
                            anyDiscrepancy = true;
                        }

                        // Cập nhật chi tiết phiếu chuyển kho
                        Integer targetLotId = null;
                        int balanceAfter = 0;
                        if (received > 0) {
                            targetLotId = findOrCreateTargetLot(conn, branchId, line.fromLotId);
                            balanceAfter = transferRepository.upsertLotStock(
                                    conn, branchId, item.drugId, targetLotId, received
                            );

                            String ledgerNote = buildLedgerNote(header.transferCode, received, missing, damaged, item.reason);
                            ledgerService.recordMovement(
                                    conn,
                                    branchId,
                                    item.drugId,
                                    targetLotId,
                                    "TRANSFER_IN",
                                    received,
                                    balanceAfter,
                                    null,
                                    "TRANSFER",
                                    transferId,
                                    header.transferCode,
                                    ledgerNote,
                                    userId
                            );
                        }

                        linePs.setInt(1, received);
                        linePs.setInt(2, missing);
                        linePs.setInt(3, damaged);
                        linePs.setString(4, item.reason != null ? item.reason.trim() : null);
                        if (targetLotId != null) {
                            linePs.setInt(5, targetLotId);
                        } else {
                            linePs.setNull(5, Types.BIGINT);
                        }
                        linePs.setLong(6, line.id);
                        linePs.setLong(7, transferId);
                        linePs.addBatch();

                        ReceiveTransferResponse.ReceivedItemSummary summary = new ReceiveTransferResponse.ReceivedItemSummary();
                        summary.transferItemId = line.id;
                        summary.drugId = item.drugId;
                        summary.lotId = targetLotId != null ? targetLotId : item.lotId;
                        summary.lotNumber = line.lotNumber;
                        summary.transferredQuantity = line.transferredQuantity;
                        summary.receivedQuantity = received;
                        summary.missingQuantity = missing;
                        summary.damagedQuantity = damaged;
                        summary.reason = item.reason != null ? item.reason.trim() : null;
                        summary.targetBalanceAfter = balanceAfter;
                        response.items.add(summary);
                    }
                    if (processedLineIds.size() != expectedLines.size()) {
                        throw new IllegalArgumentException("Thiếu dòng nhận hàng trong payload");
                    }
                    linePs.executeBatch();
                }

                // 3. Cập nhật trạng thái và ghi chú phiếu chuyển kho
                String newStatus = "RECEIVED";
                String updateHeaderSql = "UPDATE inventory.StockTransfers " +
                        "SET Status = ?, Note = ?, ReceivedAt = SYSDATETIME() WHERE TransferId = ?";
                try (PreparedStatement headerPs = conn.prepareStatement(updateHeaderSql)) {
                    headerPs.setString(1, newStatus);
                    headerPs.setString(2, response.note);
                    headerPs.setLong(3, transferId);
                    headerPs.executeUpdate();
                }

                response.status = newStatus;
                response.hasDiscrepancy = anyDiscrepancy;

                conn.commit();
                conn.setAutoCommit(prevAutoCommit);
                return response;
            } catch (Exception ex) {
                try {
                    conn.rollback();
                    conn.setAutoCommit(prevAutoCommit);
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                if (ex instanceof RuntimeException) {
                    throw (RuntimeException) ex;
                }
                if (ex instanceof SQLException) {
                    throw (SQLException) ex;
                }
                throw new RuntimeException("Lỗi khi ghi nhận chênh lệch nhận hàng chuyển kho", ex);
            }
        }
    }

    private String buildLedgerNote(String code, int received, int missing, int damaged, String reason) {
        StringBuilder sb = new StringBuilder("Nhận chuyển kho ").append(code)
                .append(" (thực nhận=").append(received);
        if (missing > 0) sb.append(", thiếu=").append(missing);
        if (damaged > 0) sb.append(", hỏng=").append(damaged);
        sb.append(")");
        if (reason != null && !reason.isBlank()) {
            sb.append(" - Lý do: ").append(reason.trim());
        }
        return sb.toString();
    }

    private TransferHeader lockAndLoadHeader(Connection conn, long transferId) throws SQLException {
        String sql = "SELECT TransferId, TransferCode, FromBranchId, ToBranchId, Status, Note " +
                "FROM inventory.StockTransfers WITH (UPDLOCK, ROWLOCK) WHERE TransferId = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, transferId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                TransferHeader h = new TransferHeader();
                h.id = rs.getLong("TransferId");
                h.transferCode = rs.getString("TransferCode");
                h.sourceBranchId = rs.getInt("FromBranchId");
                h.targetBranchId = rs.getInt("ToBranchId");
                h.status = rs.getString("Status");
                h.note = rs.getString("Note");
                return h;
            }
        }
    }

    private Map<String, TransferLine> loadTransferLines(Connection conn, long transferId) throws SQLException {
        String sql = "SELECT c.TransferDetailId, l.DrugId, c.FromLotId, l.LotNumber, c.QuantitySent " +
                "FROM inventory.StockTransferDetails c " +
                "JOIN inventory.DrugLots l ON c.FromLotId = l.LotId " +
                "WHERE c.TransferId = ? ORDER BY c.TransferDetailId";
        Map<String, TransferLine> map = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, transferId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    TransferLine line = new TransferLine();
                    line.id = rs.getLong("TransferDetailId");
                    line.drugId = rs.getInt("DrugId");
                    line.fromLotId = Math.toIntExact(rs.getLong("FromLotId"));
                    line.lotNumber = rs.getString("LotNumber");
                    line.transferredQuantity = rs.getBigDecimal("QuantitySent").intValueExact();
                    String key = line.drugId + ":" + line.fromLotId;
                    if (map.put(key, line) != null) {
                        throw new SQLException("Phiếu chuyển có nhiều dòng trùng thuốc/lô, không thể nhận an toàn");
                    }
                }
            }
        }
        return map;
    }

    private int findOrCreateTargetLot(Connection conn, int targetBranchId, int sourceLotId) throws SQLException {
        String sourceSql = "SELECT DrugId, LotNumber, ManufactureDate, " +
                "ExpiryDate, UnitCostBase, IsBlocked FROM inventory.DrugLots WHERE LotId = ?";
        int drugId;
        String lotNumber;
        java.sql.Date manufactureDate;
        java.sql.Date expiryDate;
        java.math.BigDecimal unitCost;
        boolean isBlocked;
        try (PreparedStatement sourcePs = conn.prepareStatement(sourceSql)) {
            sourcePs.setLong(1, sourceLotId);
            try (ResultSet source = sourcePs.executeQuery()) {
                if (!source.next()) {
                    throw new NoSuchElementException("Không tìm thấy lô nguồn " + sourceLotId);
                }
                drugId = source.getInt("DrugId");
                lotNumber = source.getString("LotNumber");
                manufactureDate = source.getDate("ManufactureDate");
                expiryDate = source.getDate("ExpiryDate");
                unitCost = source.getBigDecimal("UnitCostBase");
                isBlocked = source.getBoolean("IsBlocked");
            }
        }

        String targetSql = "SELECT LotId FROM inventory.DrugLots WITH (UPDLOCK, HOLDLOCK) " +
                "WHERE BranchId = ? AND DrugId = ? AND LotNumber = ?";
        try (PreparedStatement targetPs = conn.prepareStatement(targetSql)) {
            targetPs.setInt(1, targetBranchId);
            targetPs.setInt(2, drugId);
            targetPs.setString(3, lotNumber);
            try (ResultSet target = targetPs.executeQuery()) {
                if (target.next()) {
                    return Math.toIntExact(target.getLong("LotId"));
                }
            }
        }

        String insertSql = "INSERT INTO inventory.DrugLots " +
                "(BranchId, DrugId, PurchaseReceiptDetailId, LotNumber, ManufactureDate, " +
                "ExpiryDate, UnitCostBase, IsBlocked) VALUES (?, ?, NULL, ?, ?, ?, ?, ?)";
        try (PreparedStatement insertPs = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
            insertPs.setInt(1, targetBranchId);
            insertPs.setInt(2, drugId);
            insertPs.setString(3, lotNumber);
            if (manufactureDate == null) {
                insertPs.setNull(4, Types.DATE);
            } else {
                insertPs.setDate(4, manufactureDate);
            }
            insertPs.setDate(5, expiryDate);
            insertPs.setBigDecimal(6, unitCost);
            insertPs.setBoolean(7, isBlocked);
            insertPs.executeUpdate();
            try (ResultSet generated = insertPs.getGeneratedKeys()) {
                if (!generated.next()) {
                    throw new SQLException("Không lấy được ID lô mới tại chi nhánh nhận");
                }
                int targetLotId = Math.toIntExact(generated.getLong(1));
                try (PreparedStatement stockPs = conn.prepareStatement(
                        "INSERT INTO inventory.StockByLot (LotId, QuantityBase) VALUES (?, 0)")) {
                    stockPs.setLong(1, targetLotId);
                    stockPs.executeUpdate();
                }
                return targetLotId;
            }
        }
    }

    private static class TransferHeader {
        long id;
        String transferCode;
        int sourceBranchId;
        int targetBranchId;
        String status;
        String note;
    }

    private static class TransferLine {
        long id;
        int drugId;
        int fromLotId;
        String lotNumber;
        int transferredQuantity;
    }
}