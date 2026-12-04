package repositories.adjustments;

import models.adjustments.StockAdjustment;
import models.adjustments.StockAdjustmentItem;
import models.adjustments.StockAdjustmentLedgerResponse;
import play.db.Database;
import services.StockLedgerService;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Singleton
public class SqlStockAdjustmentRepository implements StockAdjustmentRepository {

    private final Database db;
    private final StockLedgerService ledgerService;

    @Inject
    public SqlStockAdjustmentRepository(Database db, StockLedgerService ledgerService) {
        this.db = db;
        this.ledgerService = ledgerService;
    }

    @Override
    public StockAdjustment save(StockAdjustment adjustment) {
        try (Connection conn = db.getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                if (adjustment.getId() == null) {
                    insertHeader(conn, adjustment);
                } else {
                    updateHeader(conn, adjustment);
                }
                saveItems(conn, adjustment);
                conn.commit();
                conn.setAutoCommit(previousAutoCommit);
                return adjustment;
            } catch (Exception e) {
                rollback(conn, previousAutoCommit, e);
                if (e instanceof RuntimeException) throw (RuntimeException) e;
                throw new IllegalStateException("Lỗi khi lưu phiếu điều chỉnh", e);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Không thể kết nối cơ sở dữ liệu khi lưu phiếu điều chỉnh", e);
        }
    }

    @Override
    public Optional<StockAdjustment> findById(Long id) {
        String sql = "SELECT AdjustmentId, AdjustmentCode, BranchId, Status, Reason, Note, CreatedBy, ApprovedBy, " +
                "CreatedAt, ApprovedAt FROM inventory.StockAdjustments WHERE AdjustmentId = ?";
        try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            StockAdjustment adjustment;
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                adjustment = mapHeader(rs);
            }
            adjustment.setItems(loadItems(conn, id));
            return Optional.of(adjustment);
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi khi đọc phiếu điều chỉnh #" + id, e);
        }
    }

    @Override
    public List<StockAdjustment> findAll(Long branchId, String status) {
        StringBuilder sql = new StringBuilder(
                "SELECT AdjustmentId, AdjustmentCode, BranchId, Status, Reason, Note, CreatedBy, ApprovedBy, " +
                        "CreatedAt, ApprovedAt FROM inventory.StockAdjustments WHERE 1 = 1");
        if (branchId != null) sql.append(" AND BranchId = ?");
        if (status != null && !status.isBlank()) sql.append(" AND Status = ?");
        sql.append(" ORDER BY CreatedAt DESC, AdjustmentId DESC");
        try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int index = 1;
            if (branchId != null) ps.setLong(index++, branchId);
            if (status != null && !status.isBlank()) ps.setString(index, toDatabaseStatus(status));
            List<StockAdjustment> result = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(mapHeader(rs));
            }
            for (StockAdjustment adjustment : result) {
                adjustment.setItems(loadItems(conn, adjustment.getId()));
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi khi tra cứu danh sách phiếu điều chỉnh", e);
        }
    }

    @Override
    public long nextSequenceForToday(String datePrefix) {
        String sql = "SELECT COALESCE(MAX(TRY_CONVERT(BIGINT, RIGHT(AdjustmentCode, 4))), 0) + 1 " +
                "FROM inventory.StockAdjustments WHERE AdjustmentCode LIKE ?";
        try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "DC-" + datePrefix + "-%");
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("Không tạo được số thứ tự phiếu điều chỉnh");
                return rs.getLong(1);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi khi sinh số phiếu điều chỉnh", e);
        }
    }

    @Override
    public Optional<BranchLotStock> findBranchLotStock(Long branchId, Long lotId) {
        String sql = "SELECT l.BranchId, l.DrugId, l.LotId, l.LotNumber, s.QuantityBase " +
                "FROM inventory.DrugLots l JOIN inventory.StockByLot s ON s.LotId = l.LotId " +
                "WHERE l.BranchId = ? AND l.LotId = ?";
        try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, branchId);
            ps.setLong(2, lotId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(new BranchLotStock(
                        rs.getLong("BranchId"),
                        rs.getLong("DrugId"),
                        rs.getLong("LotId"),
                        rs.getString("LotNumber"),
                        rs.getBigDecimal("QuantityBase").intValueExact()));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi khi đọc tồn lô #" + lotId, e);
        }
    }

    @Override
    public void updateBranchLotQuantity(Long branchId, Long lotId, int newQuantity) {
        String sql = "UPDATE s SET QuantityBase = ?, UpdatedAt = SYSDATETIME() " +
                "FROM inventory.StockByLot s JOIN inventory.DrugLots l ON l.LotId = s.LotId " +
                "WHERE l.BranchId = ? AND l.LotId = ?";
        try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, newQuantity);
            ps.setLong(2, branchId);
            ps.setLong(3, lotId);
            if (ps.executeUpdate() != 1) {
                throw new IllegalStateException("Không tìm thấy lô #" + lotId + " tại chi nhánh #" + branchId);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi khi cập nhật tồn lô #" + lotId, e);
        }
    }

    @Override
    public void recordAdjustmentLedger(
            Long adjustmentId, Long branchId, Long drugId, Long lotId, int deltaQuantity, String reason) {
        StockAdjustment adjustment = findById(adjustmentId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu điều chỉnh #" + adjustmentId));
        BranchLotStock stock = findBranchLotStock(branchId, lotId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tồn lô #" + lotId));
        try (Connection conn = db.getConnection()) {
            ledgerService.recordMovement(
                    conn,
                    Math.toIntExact(branchId),
                    Math.toIntExact(drugId),
                    Math.toIntExact(lotId),
                    "ADJUSTMENT",
                    deltaQuantity,
                    stock.currentQuantity,
                    null,
                    "STOCK_ADJUSTMENT",
                    adjustmentId,
                    adjustment.getAdjustmentCode(),
                    reason,
                    Math.toIntExact(adjustment.getApprovedBy() == null ? adjustment.getCreatedBy() : adjustment.getApprovedBy()));
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi khi ghi ledger điều chỉnh #" + adjustmentId, e);
        }
    }

    @Override
    public StockAdjustmentLedgerResponse.StockLedgerRecord saveLedgerRecord(
            StockAdjustmentLedgerResponse.StockLedgerRecord record) {
        return record;
    }

    @Override
    public List<StockAdjustmentLedgerResponse.StockLedgerRecord> findLedgerByAdjustmentId(Long adjustmentId) {
        String sql = "SELECT sl.StockLedgerId, sl.ReferenceId, a.AdjustmentCode, sl.BranchId, sl.DrugId, " +
                "sl.LotId, l.LotNumber, sl.TransactionType, sl.ReferenceType, sl.QuantityChange, " +
                "d.AfterQuantity, sl.Note, sl.CreatedBy, sl.CreatedAt " +
                "FROM inventory.StockLedger sl " +
                "JOIN inventory.StockAdjustments a ON a.AdjustmentId = sl.ReferenceId " +
                "JOIN inventory.DrugLots l ON l.LotId = sl.LotId " +
                "JOIN inventory.StockAdjustmentDetails d ON d.AdjustmentId = a.AdjustmentId AND d.LotId = sl.LotId " +
                "WHERE sl.ReferenceType = 'STOCK_ADJUSTMENT' AND sl.ReferenceId = ? " +
                "ORDER BY sl.StockLedgerId";
        try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, adjustmentId);
            List<StockAdjustmentLedgerResponse.StockLedgerRecord> records = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    StockAdjustmentLedgerResponse.StockLedgerRecord record =
                            new StockAdjustmentLedgerResponse.StockLedgerRecord();
                    record.setId(rs.getLong("StockLedgerId"));
                    record.setAdjustmentId(rs.getLong("ReferenceId"));
                    record.setAdjustmentCode(rs.getString("AdjustmentCode"));
                    record.setBranchId(rs.getLong("BranchId"));
                    record.setDrugId(rs.getLong("DrugId"));
                    record.setLotId(rs.getLong("LotId"));
                    record.setLotNumber(rs.getString("LotNumber"));
                    record.setMovementType(StockAdjustmentLedgerResponse.StockLedgerRecord.MOVEMENT_TYPE_ADJUSTMENT);
                    record.setReferenceType(rs.getString("ReferenceType"));
                    record.setDeltaQuantity(rs.getBigDecimal("QuantityChange").intValueExact());
                    record.setBalanceAfter(rs.getBigDecimal("AfterQuantity").intValueExact());
                    record.setReason(rs.getString("Note"));
                    long createdBy = rs.getLong("CreatedBy");
                    record.setCreatedBy(rs.wasNull() ? null : createdBy);
                    record.setCreatedAt(rs.getTimestamp("CreatedAt").toInstant());
                    records.add(record);
                }
            }
            return records;
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi khi tra cứu ledger phiếu điều chỉnh #" + adjustmentId, e);
        }
    }

    @Override
    public StockAdjustment approveAtomically(StockAdjustment adjustment, Long actorId) {
        try (Connection conn = db.getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                String lockSql = "SELECT Status FROM inventory.StockAdjustments WITH (UPDLOCK, ROWLOCK) " +
                        "WHERE AdjustmentId = ? AND BranchId = ?";
                try (PreparedStatement ps = conn.prepareStatement(lockSql)) {
                    ps.setLong(1, adjustment.getId());
                    ps.setLong(2, adjustment.getBranchId());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next() || !"PENDING".equalsIgnoreCase(rs.getString("Status"))) {
                            throw new IllegalStateException("Phiếu điều chỉnh không còn ở trạng thái chờ duyệt");
                        }
                    }
                }

                String stockSql = "SELECT s.QuantityBase FROM inventory.StockByLot s WITH (UPDLOCK, ROWLOCK) " +
                        "JOIN inventory.DrugLots l ON l.LotId = s.LotId " +
                        "WHERE l.BranchId = ? AND l.DrugId = ? AND l.LotId = ?";
                for (StockAdjustmentItem item : adjustment.getItems()) {
                    int before;
                    try (PreparedStatement ps = conn.prepareStatement(stockSql)) {
                        ps.setLong(1, adjustment.getBranchId());
                        ps.setLong(2, item.getDrugId());
                        ps.setLong(3, item.getLotId());
                        try (ResultSet rs = ps.executeQuery()) {
                            if (!rs.next()) throw new IllegalStateException("Không tìm thấy lô #" + item.getLotId());
                            before = rs.getBigDecimal("QuantityBase").intValueExact();
                        }
                    }
                    int after;
                    try {
                        after = Math.addExact(before, item.getAdjustmentQuantity());
                    } catch (ArithmeticException overflow) {
                        throw new IllegalStateException("Số lượng sau điều chỉnh vượt giới hạn", overflow);
                    }
                    if (after < 0) throw new IllegalStateException("Điều chỉnh làm tồn lô âm: " + item.getLotId());

                    String updateStock = "UPDATE s SET QuantityBase = ?, UpdatedAt = SYSDATETIME() " +
                            "FROM inventory.StockByLot s JOIN inventory.DrugLots l ON l.LotId = s.LotId " +
                            "WHERE l.BranchId = ? AND l.DrugId = ? AND l.LotId = ?";
                    try (PreparedStatement ps = conn.prepareStatement(updateStock)) {
                        ps.setInt(1, after);
                        ps.setLong(2, adjustment.getBranchId());
                        ps.setLong(3, item.getDrugId());
                        ps.setLong(4, item.getLotId());
                        if (ps.executeUpdate() != 1) throw new SQLException("Không cập nhật được tồn lô " + item.getLotId());
                    }

                    String updateDetail = "UPDATE inventory.StockAdjustmentDetails " +
                            "SET BeforeQuantity = ?, AfterQuantity = ? WHERE AdjustmentId = ? AND LotId = ?";
                    try (PreparedStatement ps = conn.prepareStatement(updateDetail)) {
                        ps.setInt(1, before);
                        ps.setInt(2, after);
                        ps.setLong(3, adjustment.getId());
                        ps.setLong(4, item.getLotId());
                        if (ps.executeUpdate() != 1) throw new SQLException("Không tìm thấy chi tiết lô " + item.getLotId());
                    }
                    item.setBeforeQuantity(before);
                    item.setAfterQuantity(after);

                    ledgerService.recordMovement(
                            conn,
                            Math.toIntExact(adjustment.getBranchId()),
                            Math.toIntExact(item.getDrugId()),
                            Math.toIntExact(item.getLotId()),
                            "ADJUSTMENT",
                            item.getAdjustmentQuantity(),
                            after,
                            null,
                            "STOCK_ADJUSTMENT",
                            adjustment.getId(),
                            adjustment.getAdjustmentCode(),
                            item.getReason(),
                            Math.toIntExact(actorId));
                }

                String updateHeader = "UPDATE inventory.StockAdjustments SET Status = 'APPROVED', " +
                        "ApprovedBy = ?, ApprovedAt = SYSDATETIME() WHERE AdjustmentId = ? AND Status = 'PENDING'";
                try (PreparedStatement ps = conn.prepareStatement(updateHeader)) {
                    ps.setLong(1, actorId);
                    ps.setLong(2, adjustment.getId());
                    if (ps.executeUpdate() != 1) throw new IllegalStateException("Phiếu đã được xử lý");
                }
                conn.commit();
                conn.setAutoCommit(previousAutoCommit);
                return findById(adjustment.getId()).orElseThrow(
                        () -> new IllegalStateException("Không thể tải lại phiếu điều chỉnh sau khi duyệt"));
            } catch (Exception e) {
                rollback(conn, previousAutoCommit, e);
                if (e instanceof RuntimeException) throw (RuntimeException) e;
                throw new IllegalStateException("Lỗi khi duyệt phiếu điều chỉnh", e);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi cơ sở dữ liệu khi duyệt phiếu điều chỉnh", e);
        }
    }

    private void insertHeader(Connection conn, StockAdjustment adjustment) throws SQLException {
        String sql = "INSERT INTO inventory.StockAdjustments " +
                "(AdjustmentCode, BranchId, Status, Reason, Note, CreatedBy) VALUES (?, ?, 'PENDING', ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, adjustment.getAdjustmentCode());
            ps.setLong(2, adjustment.getBranchId());
            ps.setString(3, adjustment.getReason());
            ps.setString(4, adjustment.getNote());
            ps.setLong(5, adjustment.getCreatedBy());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Không lấy được AdjustmentId vừa tạo");
                adjustment.setId(keys.getLong(1));
            }
        }
    }

    private void updateHeader(Connection conn, StockAdjustment adjustment) throws SQLException {
        String sql = "UPDATE inventory.StockAdjustments SET Status = ?, Reason = ?, Note = ?, " +
                "ApprovedBy = ?, ApprovedAt = ? WHERE AdjustmentId = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, toDatabaseStatus(adjustment.getStatus()));
            ps.setString(2, adjustment.getReason());
            ps.setString(3, adjustment.getNote());
            setLong(ps, 4, adjustment.getApprovedBy());
            setInstant(ps, 5, adjustment.getApprovedAt());
            ps.setLong(6, adjustment.getId());
            if (ps.executeUpdate() != 1) throw new SQLException("Không tìm thấy phiếu điều chỉnh " + adjustment.getId());
        }
    }

    private void saveItems(Connection conn, StockAdjustment adjustment) throws SQLException {
        String insert = "INSERT INTO inventory.StockAdjustmentDetails " +
                "(AdjustmentId, DrugId, LotId, BeforeQuantity, DeltaQuantity, AfterQuantity, Reason) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)";
        String update = "UPDATE inventory.StockAdjustmentDetails SET BeforeQuantity = ?, DeltaQuantity = ?, " +
                "AfterQuantity = ?, Reason = ? WHERE AdjustmentDetailId = ? AND AdjustmentId = ?";
        for (StockAdjustmentItem item : adjustment.getItems()) {
            if (item.getId() == null) {
                try (PreparedStatement ps = conn.prepareStatement(insert, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setLong(1, adjustment.getId());
                    ps.setLong(2, item.getDrugId());
                    ps.setLong(3, item.getLotId());
                    ps.setInt(4, item.getBeforeQuantity());
                    ps.setInt(5, item.getAdjustmentQuantity());
                    ps.setInt(6, item.getAfterQuantity());
                    ps.setString(7, item.getReason());
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("Không lấy được AdjustmentDetailId");
                        item.setId(keys.getLong(1));
                    }
                }
            } else {
                try (PreparedStatement ps = conn.prepareStatement(update)) {
                    ps.setInt(1, item.getBeforeQuantity());
                    ps.setInt(2, item.getAdjustmentQuantity());
                    ps.setInt(3, item.getAfterQuantity());
                    ps.setString(4, item.getReason());
                    ps.setLong(5, item.getId());
                    ps.setLong(6, adjustment.getId());
                    if (ps.executeUpdate() != 1) {
                        throw new SQLException("Không tìm thấy chi tiết điều chỉnh #" + item.getId());
                    }
                }
            }
            item.setAdjustmentId(adjustment.getId());
        }
    }

    private List<StockAdjustmentItem> loadItems(Connection conn, Long id) throws SQLException {
        String sql = "SELECT d.AdjustmentDetailId, d.AdjustmentId, d.DrugId, d.LotId, l.LotNumber, " +
                "d.BeforeQuantity, d.DeltaQuantity, d.AfterQuantity, d.Reason " +
                "FROM inventory.StockAdjustmentDetails d JOIN inventory.DrugLots l ON l.LotId = d.LotId " +
                "WHERE d.AdjustmentId = ? ORDER BY d.AdjustmentDetailId";
        List<StockAdjustmentItem> items = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    StockAdjustmentItem item = new StockAdjustmentItem();
                    item.setId(rs.getLong("AdjustmentDetailId"));
                    item.setAdjustmentId(rs.getLong("AdjustmentId"));
                    item.setDrugId(rs.getLong("DrugId"));
                    item.setLotId(rs.getLong("LotId"));
                    item.setLotNumber(rs.getString("LotNumber"));
                    item.setBeforeQuantity(rs.getBigDecimal("BeforeQuantity").intValueExact());
                    item.setAdjustmentQuantity(rs.getBigDecimal("DeltaQuantity").intValueExact());
                    item.setAfterQuantity(rs.getBigDecimal("AfterQuantity").intValueExact());
                    item.setReason(rs.getString("Reason"));
                    items.add(item);
                }
            }
        }
        return items;
    }

    private StockAdjustment mapHeader(ResultSet rs) throws SQLException {
        StockAdjustment adjustment = new StockAdjustment();
        adjustment.setId(rs.getLong("AdjustmentId"));
        adjustment.setAdjustmentCode(rs.getString("AdjustmentCode"));
        adjustment.setBranchId(rs.getLong("BranchId"));
        adjustment.setStatus(fromDatabaseStatus(rs.getString("Status")));
        adjustment.setReason(rs.getString("Reason"));
        adjustment.setNote(rs.getString("Note"));
        adjustment.setCreatedBy(rs.getLong("CreatedBy"));
        long approvedBy = rs.getLong("ApprovedBy");
        adjustment.setApprovedBy(rs.wasNull() ? null : approvedBy);
        adjustment.setCreatedAt(rs.getTimestamp("CreatedAt").toInstant());
        Timestamp approvedAt = rs.getTimestamp("ApprovedAt");
        adjustment.setApprovedAt(approvedAt == null ? null : approvedAt.toInstant());
        return adjustment;
    }

    private String toDatabaseStatus(String status) {
        if (StockAdjustment.STATUS_PENDING.equalsIgnoreCase(status)) return "PENDING";
        if (StockAdjustment.STATUS_APPROVED.equalsIgnoreCase(status)) return "APPROVED";
        if (StockAdjustment.STATUS_CANCELLED.equalsIgnoreCase(status)) return "CANCELLED";
        return status;
    }

    private String fromDatabaseStatus(String status) {
        if ("PENDING".equalsIgnoreCase(status)) return StockAdjustment.STATUS_PENDING;
        if ("APPROVED".equalsIgnoreCase(status)) return StockAdjustment.STATUS_APPROVED;
        if ("CANCELLED".equalsIgnoreCase(status)) return StockAdjustment.STATUS_CANCELLED;
        return status;
    }

    private void setLong(PreparedStatement ps, int index, Long value) throws SQLException {
        if (value == null) ps.setNull(index, Types.INTEGER);
        else ps.setLong(index, value);
    }

    private void setInstant(PreparedStatement ps, int index, Instant value) throws SQLException {
        if (value == null) ps.setNull(index, Types.TIMESTAMP);
        else ps.setTimestamp(index, Timestamp.from(value));
    }

    private void rollback(Connection conn, boolean previousAutoCommit, Exception failure) {
        try {
            conn.rollback();
            conn.setAutoCommit(previousAutoCommit);
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
    }
}
