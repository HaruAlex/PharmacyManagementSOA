package repositories.stocktakes;

import models.stocktakes.Stocktake;
import models.stocktakes.StocktakeItem;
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
public class SqlStocktakeRepository implements StocktakeRepository {

    private final Database db;
    private final StockLedgerService ledgerService;

    @Inject
    public SqlStocktakeRepository(Database db, StockLedgerService ledgerService) {
        this.db = db;
        this.ledgerService = ledgerService;
    }

    @Override
    public Stocktake save(Stocktake stocktake) {
        String headerSql;
        try (Connection conn = db.getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                if (stocktake.getId() == null) {
                    headerSql = "INSERT INTO inventory.Stocktakes " +
                            "(StocktakeCode, BranchId, CreatedBy, Status, StartedAt, CompletedAt, CompletedBy, Note) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
                    try (PreparedStatement ps = conn.prepareStatement(headerSql, Statement.RETURN_GENERATED_KEYS)) {
                        bindHeader(ps, stocktake, false);
                        ps.executeUpdate();
                        try (ResultSet keys = ps.getGeneratedKeys()) {
                            if (!keys.next()) {
                                throw new SQLException("Không lấy được StocktakeId vừa tạo");
                            }
                            stocktake.setId(keys.getLong(1));
                        }
                    }
                } else {
                    headerSql = "UPDATE inventory.Stocktakes SET Status = ?, CompletedAt = ?, CompletedBy = ?, Note = ? " +
                            "WHERE StocktakeId = ?";
                    try (PreparedStatement ps = conn.prepareStatement(headerSql)) {
                        ps.setString(1, toDatabaseStatus(stocktake.getStatus()));
                        setInstant(ps, 2, stocktake.getCompletedAt());
                        setLong(ps, 3, stocktake.getCompletedBy());
                        ps.setString(4, stocktake.getNote());
                        ps.setLong(5, stocktake.getId());
                        if (ps.executeUpdate() != 1) {
                            throw new SQLException("Không tìm thấy phiếu kiểm kê #" + stocktake.getId());
                        }
                    }
                }

                saveItems(conn, stocktake);
                conn.commit();
                conn.setAutoCommit(previousAutoCommit);
                return stocktake;
            } catch (Exception e) {
                rollback(conn, previousAutoCommit, e);
                throw propagate("Lỗi khi lưu phiếu kiểm kê", e);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Không thể kết nối cơ sở dữ liệu khi lưu phiếu kiểm kê", e);
        }
    }

    @Override
    public Optional<Stocktake> findById(Long id) {
        String sql = "SELECT StocktakeId, StocktakeCode, BranchId, Status, CreatedBy, CompletedBy, " +
                "StartedAt, CompletedAt, Note FROM inventory.Stocktakes WHERE StocktakeId = ?";
        try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            Stocktake stocktake;
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                stocktake = mapHeader(rs);
            }
            stocktake.setItems(loadItems(conn, id));
            return Optional.of(stocktake);
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi khi đọc phiếu kiểm kê #" + id, e);
        }
    }

    @Override
    public List<Stocktake> findAll(Long branchId, String status) {
        StringBuilder sql = new StringBuilder(
                "SELECT StocktakeId, StocktakeCode, BranchId, Status, CreatedBy, CompletedBy, StartedAt, CompletedAt, Note " +
                        "FROM inventory.Stocktakes WHERE 1 = 1");
        if (branchId != null) {
            sql.append(" AND BranchId = ?");
        }
        if (status != null && !status.isBlank()) {
            sql.append(" AND Status = ?");
        }
        sql.append(" ORDER BY StartedAt DESC, StocktakeId DESC");

        try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int index = 1;
            if (branchId != null) {
                ps.setLong(index++, branchId);
            }
            if (status != null && !status.isBlank()) {
                ps.setString(index, toDatabaseStatus(status));
            }
            List<Stocktake> result = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapHeader(rs));
                }
            }
            for (Stocktake stocktake : result) {
                stocktake.setItems(loadItems(conn, stocktake.getId()));
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi khi tra cứu danh sách phiếu kiểm kê", e);
        }
    }

    @Override
    public List<BranchLotSnapshot> findBranchLotSnapshots(Long branchId) {
        String sql = "SELECT l.DrugId, l.LotId, l.LotNumber, s.QuantityBase " +
                "FROM inventory.DrugLots l JOIN inventory.StockByLot s ON s.LotId = l.LotId " +
                "WHERE l.BranchId = ? ORDER BY l.LotId";
        try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, branchId);
            List<BranchLotSnapshot> result = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(snapshot(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi khi đọc tồn kho chi nhánh #" + branchId, e);
        }
    }

    @Override
    public Optional<BranchLotSnapshot> findBranchLotSnapshot(Long branchId, Long lotId) {
        String sql = "SELECT l.DrugId, l.LotId, l.LotNumber, s.QuantityBase " +
                "FROM inventory.DrugLots l JOIN inventory.StockByLot s ON s.LotId = l.LotId " +
                "WHERE l.BranchId = ? AND l.LotId = ?";
        try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, branchId);
            ps.setLong(2, lotId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(snapshot(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi khi đọc tồn lô #" + lotId, e);
        }
    }

    @Override
    public int adjustBranchLotStock(Long branchId, Long drugId, Long lotId, int newQuantity) {
        String sql = "UPDATE s SET QuantityBase = ?, UpdatedAt = SYSDATETIME() " +
                "FROM inventory.StockByLot s JOIN inventory.DrugLots l ON l.LotId = s.LotId " +
                "WHERE l.BranchId = ? AND l.DrugId = ? AND l.LotId = ?";
        try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, newQuantity);
            ps.setLong(2, branchId);
            ps.setLong(3, drugId);
            ps.setLong(4, lotId);
            if (ps.executeUpdate() != 1) {
                throw new IllegalStateException("Không tìm thấy tồn lô #" + lotId + " tại chi nhánh #" + branchId);
            }
            return newQuantity;
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi khi cập nhật tồn kho lô #" + lotId, e);
        }
    }

    @Override
    public void recordStocktakeLedger(
            Long branchId,
            Long drugId,
            Long lotId,
            Long referenceId,
            int quantityChange,
            int balanceAfter,
            Long userId,
            String note
    ) {
        try (Connection conn = db.getConnection()) {
            ledgerService.recordMovement(
                    conn,
                    Math.toIntExact(branchId),
                    Math.toIntExact(drugId),
                    Math.toIntExact(lotId),
                    "STOCKTAKE",
                    quantityChange,
                    balanceAfter,
                    null,
                    "STOCKTAKE",
                    referenceId,
                    null,
                    note,
                    userId == null ? null : Math.toIntExact(userId));
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi khi ghi ledger kiểm kê #" + referenceId, e);
        }
    }

    @Override
    public Stocktake completeAtomically(Stocktake stocktake, Long userId) {
        try (Connection conn = db.getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                String lockSql = "SELECT Status FROM inventory.Stocktakes WITH (UPDLOCK, ROWLOCK) " +
                        "WHERE StocktakeId = ? AND BranchId = ?";
                try (PreparedStatement ps = conn.prepareStatement(lockSql)) {
                    ps.setLong(1, stocktake.getId());
                    ps.setLong(2, stocktake.getBranchId());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next() || !"DRAFT".equalsIgnoreCase(rs.getString("Status"))) {
                            throw new IllegalStateException("Phiếu kiểm kê không còn ở trạng thái đang kiểm kê");
                        }
                    }
                }

                for (StocktakeItem item : stocktake.getItems()) {
                    int counted = item.getCountedQuantity();
                    String updateStock = "UPDATE s SET QuantityBase = ?, UpdatedAt = SYSDATETIME() " +
                            "FROM inventory.StockByLot s JOIN inventory.DrugLots l ON l.LotId = s.LotId " +
                            "WHERE l.BranchId = ? AND l.DrugId = ? AND l.LotId = ? AND s.QuantityBase = ?";
                    try (PreparedStatement ps = conn.prepareStatement(updateStock)) {
                        ps.setInt(1, counted);
                        ps.setLong(2, stocktake.getBranchId());
                        ps.setLong(3, item.getDrugId());
                        ps.setLong(4, item.getLotId());
                        ps.setInt(5, item.getSystemQuantity());
                        if (ps.executeUpdate() != 1) {
                            throw new IllegalStateException(
                                    "Tồn lô #" + item.getLotId() + " đã thay đổi sau khi bắt đầu kiểm kê");
                        }
                    }

                    String updateDetail = "UPDATE inventory.StocktakeDetails " +
                            "SET ActualQuantity = ?, Reason = ? WHERE StocktakeDetailId = ? AND StocktakeId = ?";
                    try (PreparedStatement ps = conn.prepareStatement(updateDetail)) {
                        ps.setInt(1, counted);
                        ps.setString(2, item.getReason());
                        ps.setLong(3, item.getId());
                        ps.setLong(4, stocktake.getId());
                        if (ps.executeUpdate() != 1) {
                            throw new IllegalStateException("Không tìm thấy dòng kiểm kê #" + item.getId());
                        }
                    }

                    if (item.getDiscrepancy() != 0) {
                        String note = item.getReason() != null && !item.getReason().isBlank()
                                ? item.getReason()
                                : "Điều chỉnh kiểm kê phiếu " + stocktake.getStocktakeCode();
                        ledgerService.recordMovement(
                                conn,
                                Math.toIntExact(stocktake.getBranchId()),
                                Math.toIntExact(item.getDrugId()),
                                Math.toIntExact(item.getLotId()),
                                "STOCKTAKE",
                                item.getDiscrepancy(),
                                counted,
                                null,
                                "STOCKTAKE",
                                stocktake.getId(),
                                stocktake.getStocktakeCode(),
                                note,
                                userId == null ? null : Math.toIntExact(userId));
                    }
                }

                String completeSql = "UPDATE inventory.Stocktakes SET Status = 'COMPLETED', " +
                        "CompletedAt = SYSDATETIME(), CompletedBy = ?, Note = ? " +
                        "WHERE StocktakeId = ? AND Status = 'DRAFT'";
                try (PreparedStatement ps = conn.prepareStatement(completeSql)) {
                    setLong(ps, 1, userId);
                    ps.setString(2, stocktake.getNote());
                    ps.setLong(3, stocktake.getId());
                    if (ps.executeUpdate() != 1) {
                        throw new IllegalStateException("Không thể chốt phiếu kiểm kê đã được xử lý");
                    }
                }
                conn.commit();
                conn.setAutoCommit(previousAutoCommit);
                return findById(stocktake.getId()).orElseThrow(
                        () -> new IllegalStateException("Không thể tải lại phiếu kiểm kê sau khi chốt"));
            } catch (Exception e) {
                rollback(conn, previousAutoCommit, e);
                throw propagate("Lỗi khi chốt phiếu kiểm kê", e);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Lỗi cơ sở dữ liệu khi chốt phiếu kiểm kê", e);
        }
    }

    private void saveItems(Connection conn, Stocktake stocktake) throws SQLException {
        String insert = "INSERT INTO inventory.StocktakeDetails " +
                "(StocktakeId, LotId, SystemQuantity, ActualQuantity, Reason) VALUES (?, ?, ?, ?, ?)";
        String update = "UPDATE inventory.StocktakeDetails SET SystemQuantity = ?, ActualQuantity = ?, Reason = ? " +
                "WHERE StocktakeDetailId = ? AND StocktakeId = ?";
        for (StocktakeItem item : stocktake.getItems()) {
            if (item.getId() == null) {
                try (PreparedStatement ps = conn.prepareStatement(insert, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setLong(1, stocktake.getId());
                    ps.setLong(2, item.getLotId());
                    ps.setInt(3, item.getSystemQuantity());
                    setInteger(ps, 4, item.getCountedQuantity());
                    ps.setString(5, item.getReason());
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Không lấy được StocktakeDetailId");
                        }
                        item.setId(keys.getLong(1));
                    }
                }
            } else {
                try (PreparedStatement ps = conn.prepareStatement(update)) {
                    ps.setInt(1, item.getSystemQuantity());
                    setInteger(ps, 2, item.getCountedQuantity());
                    ps.setString(3, item.getReason());
                    ps.setLong(4, item.getId());
                    ps.setLong(5, stocktake.getId());
                    if (ps.executeUpdate() != 1) {
                        throw new SQLException("Không tìm thấy dòng kiểm kê #" + item.getId());
                    }
                }
            }
            item.setStocktakeId(stocktake.getId());
        }
    }

    private List<StocktakeItem> loadItems(Connection conn, Long stocktakeId) throws SQLException {
        String sql = "SELECT d.StocktakeDetailId, d.StocktakeId, l.DrugId, d.LotId, l.LotNumber, " +
                "d.SystemQuantity, d.ActualQuantity, d.Reason " +
                "FROM inventory.StocktakeDetails d JOIN inventory.DrugLots l ON l.LotId = d.LotId " +
                "WHERE d.StocktakeId = ? ORDER BY d.StocktakeDetailId";
        List<StocktakeItem> items = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, stocktakeId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    StocktakeItem item = new StocktakeItem();
                    item.setId(rs.getLong("StocktakeDetailId"));
                    item.setStocktakeId(rs.getLong("StocktakeId"));
                    item.setDrugId(rs.getLong("DrugId"));
                    item.setLotId(rs.getLong("LotId"));
                    item.setLotNumber(rs.getString("LotNumber"));
                    item.setSystemQuantity(rs.getBigDecimal("SystemQuantity").intValueExact());
                    java.math.BigDecimal actual = rs.getBigDecimal("ActualQuantity");
                    item.setCountedQuantity(actual == null ? null : actual.intValueExact());
                    item.setDiscrepancy(actual == null ? 0 : actual.intValueExact() - item.getSystemQuantity());
                    item.setReason(rs.getString("Reason"));
                    items.add(item);
                }
            }
        }
        return items;
    }

    private Stocktake mapHeader(ResultSet rs) throws SQLException {
        Stocktake stocktake = new Stocktake();
        stocktake.setId(rs.getLong("StocktakeId"));
        stocktake.setStocktakeCode(rs.getString("StocktakeCode"));
        stocktake.setBranchId(rs.getLong("BranchId"));
        stocktake.setStatus(fromDatabaseStatus(rs.getString("Status")));
        stocktake.setCreatedBy(rs.getLong("CreatedBy"));
        long completedBy = rs.getLong("CompletedBy");
        stocktake.setCompletedBy(rs.wasNull() ? null : completedBy);
        stocktake.setCreatedAt(toInstant(rs.getTimestamp("StartedAt")));
        stocktake.setCompletedAt(toInstant(rs.getTimestamp("CompletedAt")));
        stocktake.setNote(rs.getString("Note"));
        return stocktake;
    }

    private BranchLotSnapshot snapshot(ResultSet rs) throws SQLException {
        return new BranchLotSnapshot(
                rs.getLong("DrugId"),
                rs.getLong("LotId"),
                rs.getString("LotNumber"),
                rs.getBigDecimal("QuantityBase").intValueExact());
    }

    private String toDatabaseStatus(String status) {
        if (Stocktake.STATUS_IN_PROGRESS.equalsIgnoreCase(status)) return "DRAFT";
        if (Stocktake.STATUS_COMPLETED.equalsIgnoreCase(status)) return "COMPLETED";
        if (Stocktake.STATUS_CANCELLED.equalsIgnoreCase(status)) return "CANCELLED";
        return status;
    }

    private String fromDatabaseStatus(String status) {
        if ("DRAFT".equalsIgnoreCase(status)) return Stocktake.STATUS_IN_PROGRESS;
        if ("COMPLETED".equalsIgnoreCase(status)) return Stocktake.STATUS_COMPLETED;
        if ("CANCELLED".equalsIgnoreCase(status)) return Stocktake.STATUS_CANCELLED;
        return status;
    }

    private void bindHeader(PreparedStatement ps, Stocktake stocktake, boolean update) throws SQLException {
        ps.setString(1, stocktake.getStocktakeCode());
        ps.setLong(2, stocktake.getBranchId());
        setLong(ps, 3, stocktake.getCreatedBy());
        ps.setString(4, toDatabaseStatus(stocktake.getStatus()));
        setInstant(ps, 5, stocktake.getCreatedAt());
        setInstant(ps, 6, stocktake.getCompletedAt());
        setLong(ps, 7, stocktake.getCompletedBy());
        ps.setString(8, stocktake.getNote());
    }

    private void setInteger(PreparedStatement ps, int index, Integer value) throws SQLException {
        if (value == null) ps.setNull(index, Types.DECIMAL);
        else ps.setInt(index, value);
    }

    private void setLong(PreparedStatement ps, int index, Long value) throws SQLException {
        if (value == null) ps.setNull(index, Types.INTEGER);
        else ps.setLong(index, value);
    }

    private void setInstant(PreparedStatement ps, int index, Instant instant) throws SQLException {
        if (instant == null) ps.setNull(index, Types.TIMESTAMP);
        else ps.setTimestamp(index, Timestamp.from(instant));
    }

    private Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    private void rollback(Connection conn, boolean previousAutoCommit, Exception failure) {
        try {
            conn.rollback();
            conn.setAutoCommit(previousAutoCommit);
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
    }

    private RuntimeException propagate(String message, Exception failure) {
        if (failure instanceof RuntimeException) {
            return (RuntimeException) failure;
        }
        return new IllegalStateException(message, failure);
    }
}
