package repositories;

import models.common.PagedResponse;
import models.stockTransfers.StockTransferDto;
import models.stockTransfers.StockTransferItem;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Singleton
public class StockTransferRepository {

    private final Database db;

    @Inject
    public StockTransferRepository(Database db) {
        this.db = db;
    }

    public Database getDatabase() {
        return db;
    }

    public long createInTransitTransfer(
            Connection conn,
            String transferCode,
            int sourceBranchId,
            int targetBranchId,
            int createdBy,
            Integer approvedBy,
            String note,
            List<StockTransferItem> items
    ) throws SQLException {
        String headerSql = "INSERT INTO inventory.StockTransfers " +
                "(TransferCode, FromBranchId, ToBranchId, CreatedBy, ApprovedBy, SentAt, Status, Note) " +
                "VALUES (?, ?, ?, ?, ?, SYSDATETIME(), 'IN_TRANSIT', ?)";
        long transferId;
        try (PreparedStatement ps = conn.prepareStatement(headerSql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, transferCode);
            ps.setInt(2, sourceBranchId);
            ps.setInt(3, targetBranchId);
            ps.setInt(4, createdBy);
            if (approvedBy == null) {
                ps.setNull(5, Types.INTEGER);
            } else {
                ps.setInt(5, approvedBy);
            }
            ps.setString(6, note);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Không lấy được TransferId vừa tạo");
                }
                transferId = keys.getLong(1);
            }
        }

        String detailSql = "INSERT INTO inventory.StockTransferDetails " +
                "(TransferId, FromLotId, QuantitySent) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(detailSql)) {
            for (StockTransferItem item : items) {
                ps.setLong(1, transferId);
                ps.setLong(2, item.getLotId());
                ps.setBigDecimal(3, BigDecimal.valueOf(item.getQuantity()));
                ps.addBatch();
                item.setTransferId(transferId);
            }
            ps.executeBatch();
        }
        return transferId;
    }

    public LotStockChange debitSourceLot(
            Connection conn,
            int branchId,
            int drugId,
            long lotId,
            int quantity
    ) throws SQLException {
        String updateSql = "UPDATE s " +
                "SET s.QuantityBase = s.QuantityBase - ?, s.UpdatedAt = SYSDATETIME() " +
                "FROM inventory.StockByLot s WITH (UPDLOCK, ROWLOCK) " +
                "JOIN inventory.DrugLots l WITH (UPDLOCK, HOLDLOCK) ON l.LotId = s.LotId " +
                "WHERE s.LotId = ? AND s.QuantityBase >= ? " +
                "AND l.BranchId = ? AND l.DrugId = ? AND l.IsBlocked = 0 " +
                "AND l.ExpiryDate >= CAST(GETDATE() AS date)";
        try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
            ps.setBigDecimal(1, BigDecimal.valueOf(quantity));
            ps.setLong(2, lotId);
            ps.setBigDecimal(3, BigDecimal.valueOf(quantity));
            ps.setInt(4, branchId);
            ps.setInt(5, drugId);
            if (ps.executeUpdate() != 1) {
                throw new IllegalStateException(
                        "Không đủ tồn khả dụng hoặc lô không thuộc chi nhánh nguồn (lotId=" + lotId + ")");
            }
        }

        String readSql = "SELECT s.QuantityBase, l.UnitCostBase FROM inventory.StockByLot s " +
                "JOIN inventory.DrugLots l ON l.LotId = s.LotId " +
                "WHERE s.LotId = ? AND l.BranchId = ? AND l.DrugId = ?";
        try (PreparedStatement ps = conn.prepareStatement(readSql)) {
            ps.setLong(1, lotId);
            ps.setInt(2, branchId);
            ps.setInt(3, drugId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Không đọc lại được tồn lô sau khi xuất chuyển kho");
                }
                return new LotStockChange(rs.getBigDecimal("QuantityBase"), rs.getBigDecimal("UnitCostBase"));
            }
        }
    }

    public PagedResponse findTransfers(
            Integer branchId,
            Integer targetBranchId,
            String status,
            int page,
            int size,
            String sortOrder
    ) throws SQLException {
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (branchId != null) {
            where.append(" AND (t.FromBranchId = ? OR t.ToBranchId = ?) ");
            params.add(branchId);
            params.add(branchId);
        }
        if (targetBranchId != null) {
            where.append(" AND t.ToBranchId = ? ");
            params.add(targetBranchId);
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND t.Status = ? ");
            params.add(status.trim().toUpperCase());
        }

        String direction = "ASC".equalsIgnoreCase(sortOrder) ? "ASC" : "DESC";
        int offset = (page - 1) * size;
        String countSql = "SELECT COUNT(*) FROM inventory.StockTransfers t " + where;
        String dataSql = "SELECT t.TransferId, t.TransferCode, t.FromBranchId, t.ToBranchId, " +
                "t.Status, t.Note, t.CreatedBy, t.SentAt, t.ReceivedAt " +
                "FROM inventory.StockTransfers t " + where +
                " ORDER BY t.SentAt " + direction + ", t.TransferId " + direction +
                " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        try (Connection conn = db.getConnection()) {
            long total;
            try (PreparedStatement ps = conn.prepareStatement(countSql)) {
                setParameters(ps, params);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    total = rs.getLong(1);
                }
            }

            List<StockTransferDto> transfers = new ArrayList<>();
            List<Long> ids = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(dataSql)) {
                setParameters(ps, params);
                ps.setInt(params.size() + 1, offset);
                ps.setInt(params.size() + 2, size);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        StockTransferDto dto = mapTransfer(rs);
                        transfers.add(dto);
                        ids.add(dto.id);
                    }
                }
            }

            if (!ids.isEmpty()) {
                Map<Long, List<StockTransferItem>> items = findItemsByTransferIds(conn, ids);
                for (StockTransferDto dto : transfers) {
                    dto.items = items.getOrDefault(dto.id, Collections.emptyList());
                }
            }
            return new PagedResponse(new ArrayList<>(transfers), page, size, total);
        }
    }

    public Optional<StockTransferDto> findById(long transferId, Integer branchScope) throws SQLException {
        String sql = "SELECT TransferId, TransferCode, FromBranchId, ToBranchId, Status, Note, CreatedBy, SentAt, ReceivedAt " +
                "FROM inventory.StockTransfers WHERE TransferId = ?" +
                (branchScope == null ? "" : " AND (FromBranchId = ? OR ToBranchId = ?)");
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, transferId);
            if (branchScope != null) {
                ps.setInt(2, branchScope);
                ps.setInt(3, branchScope);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                StockTransferDto dto = mapTransfer(rs);
                dto.items = findItemsByTransferIds(conn, List.of(transferId))
                        .getOrDefault(transferId, Collections.emptyList());
                return Optional.of(dto);
            }
        }
    }

    private Map<Long, List<StockTransferItem>> findItemsByTransferIds(
            Connection conn,
            List<Long> transferIds
    ) throws SQLException {
        String placeholders = String.join(",", Collections.nCopies(transferIds.size(), "?"));
        String sql = "SELECT d.TransferDetailId, d.TransferId, source.DrugId, d.FromLotId, " +
                "source.LotNumber, d.QuantitySent, d.QuantityReceived, d.QuantityMissing, " +
                "d.QuantityDamaged, d.DiscrepancyReason, d.ToLotId " +
                "FROM inventory.StockTransferDetails d " +
                "JOIN inventory.DrugLots source ON source.LotId = d.FromLotId " +
                "WHERE d.TransferId IN (" + placeholders + ")";
        Map<Long, List<StockTransferItem>> result = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < transferIds.size(); i++) {
                ps.setLong(i + 1, transferIds.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    StockTransferItem item = new StockTransferItem();
                    item.setId(rs.getLong("TransferDetailId"));
                    item.setTransferId(rs.getLong("TransferId"));
                    item.setDrugId(rs.getInt("DrugId"));
                    item.setLotId(rs.getInt("FromLotId"));
                    item.setLotNumber(rs.getString("LotNumber"));
                    item.setQuantity(rs.getBigDecimal("QuantitySent").intValueExact());
                    item.setReceivedQuantity(nullableInteger(rs, "QuantityReceived"));
                    item.setMissingQuantity(nullableInteger(rs, "QuantityMissing"));
                    item.setDamagedQuantity(nullableInteger(rs, "QuantityDamaged"));
                    item.setDiscrepancyReason(rs.getString("DiscrepancyReason"));
                    long targetLotId = rs.getLong("ToLotId");
                    item.setTargetLotId(rs.wasNull() ? null : targetLotId);
                    result.computeIfAbsent(item.getTransferId(), ignored -> new ArrayList<>()).add(item);
                }
            }
        }
        return result;
    }

    private StockTransferDto mapTransfer(ResultSet rs) throws SQLException {
        StockTransferDto dto = new StockTransferDto();
        dto.id = rs.getLong("TransferId");
        dto.transferCode = rs.getString("TransferCode");
        dto.sourceBranchId = rs.getInt("FromBranchId");
        dto.targetBranchId = rs.getInt("ToBranchId");
        dto.status = rs.getString("Status");
        dto.note = rs.getString("Note");
        dto.createdBy = rs.getInt("CreatedBy");
        Timestamp sentAt = rs.getTimestamp("SentAt");
        dto.createdAt = sentAt == null ? null : sentAt.toLocalDateTime();
        Timestamp receivedAt = rs.getTimestamp("ReceivedAt");
        dto.receivedAt = receivedAt == null ? null : receivedAt.toLocalDateTime();
        return dto;
    }

    private Integer nullableInteger(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }

    public boolean updateNote(long transferId, Integer branchScope, String note) throws SQLException {
        String sql = "UPDATE inventory.StockTransfers SET Note=? " +
                "WHERE TransferId=? AND Status='IN_TRANSIT'" +
                (branchScope == null ? "" : " AND (FromBranchId=? OR ToBranchId=?)");
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, note);
            ps.setLong(2, transferId);
            if (branchScope != null) {
                ps.setInt(3, branchScope);
                ps.setInt(4, branchScope);
            }
            return ps.executeUpdate() == 1;
        }
    }

    public CancellationData lockForCancellation(
            Connection conn, long transferId, Integer branchScope) throws SQLException {
        String sql = "SELECT TransferId, TransferCode, FromBranchId, Status " +
                "FROM inventory.StockTransfers WITH (UPDLOCK, HOLDLOCK) " +
                "WHERE TransferId=?" +
                (branchScope == null ? "" : " AND (FromBranchId=? OR ToBranchId=?)");
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, transferId);
            if (branchScope != null) {
                ps.setInt(2, branchScope);
                ps.setInt(3, branchScope);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                if (!"IN_TRANSIT".equals(rs.getString("Status"))) {
                    throw new IllegalStateException("Chỉ hủy được phiếu chuyển đang vận chuyển");
                }
                CancellationData data = new CancellationData();
                data.transferId = rs.getLong("TransferId");
                data.transferCode = rs.getString("TransferCode");
                data.sourceBranchId = rs.getInt("FromBranchId");
                data.items = findItemsForCancellation(conn, transferId);
                return data;
            }
        }
    }

    public LotStockChange restoreSourceLot(
            Connection conn, int branchId, long lotId, int quantity) throws SQLException {
        String update = "UPDATE s SET s.QuantityBase=s.QuantityBase+?, s.UpdatedAt=SYSDATETIME() " +
                "FROM inventory.StockByLot s WITH (UPDLOCK, ROWLOCK) " +
                "JOIN inventory.DrugLots l ON l.LotId=s.LotId " +
                "WHERE s.LotId=? AND l.BranchId=? AND l.IsBlocked=0";
        try (PreparedStatement ps = conn.prepareStatement(update)) {
            ps.setBigDecimal(1, BigDecimal.valueOf(quantity));
            ps.setLong(2, lotId);
            ps.setInt(3, branchId);
            if (ps.executeUpdate() != 1) {
                throw new IllegalStateException("Không thể hoàn tồn lô " + lotId);
            }
        }
        String read = "SELECT s.QuantityBase,l.UnitCostBase,l.DrugId " +
                "FROM inventory.StockByLot s JOIN inventory.DrugLots l ON l.LotId=s.LotId " +
                "WHERE s.LotId=? AND l.BranchId=?";
        try (PreparedStatement ps = conn.prepareStatement(read)) {
            ps.setLong(1, lotId);
            ps.setInt(2, branchId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("Không đọc lại được tồn lô");
                return new LotStockChange(
                        rs.getBigDecimal("QuantityBase"),
                        rs.getBigDecimal("UnitCostBase"),
                        rs.getInt("DrugId"));
            }
        }
    }

    public boolean markCancelled(Connection conn, long transferId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE inventory.StockTransfers SET Status='CANCELLED' " +
                        "WHERE TransferId=? AND Status='IN_TRANSIT'")) {
            ps.setLong(1, transferId);
            return ps.executeUpdate() == 1;
        }
    }

    private List<StockTransferItem> findItemsForCancellation(Connection conn, long transferId)
            throws SQLException {
        String sql = "SELECT d.FromLotId,d.QuantitySent,l.DrugId " +
                "FROM inventory.StockTransferDetails d " +
                "JOIN inventory.DrugLots l ON l.LotId=d.FromLotId " +
                "WHERE d.TransferId=?";
        List<StockTransferItem> items = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, transferId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    StockTransferItem item = new StockTransferItem();
                    item.setLotId(rs.getInt("FromLotId"));
                    item.setDrugId(rs.getInt("DrugId"));
                    item.setQuantity(rs.getBigDecimal("QuantitySent").intValueExact());
                    items.add(item);
                }
            }
        }
        return items;
    }

    public static class CancellationData {
        public long transferId;
        public String transferCode;
        public int sourceBranchId;
        public List<StockTransferItem> items = new ArrayList<>();
    }

    private void setParameters(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            Object value = params.get(i);
            if (value instanceof Integer) {
                ps.setInt(i + 1, (Integer) value);
            } else if (value instanceof String) {
                ps.setString(i + 1, (String) value);
            }
        }
    }

    public static final class LotStockChange {
        public final BigDecimal balanceAfter;
        public final BigDecimal unitCost;
        public final Integer drugId;

        public LotStockChange(BigDecimal balanceAfter, BigDecimal unitCost) {
            this(balanceAfter, unitCost, null);
        }

        public LotStockChange(BigDecimal balanceAfter, BigDecimal unitCost, Integer drugId) {
            this.balanceAfter = balanceAfter;
            this.unitCost = unitCost;
            this.drugId = drugId;
        }
    }
}
