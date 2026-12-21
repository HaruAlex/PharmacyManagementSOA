package repositories.stocktakes;

import models.stocktakes.Stocktake;
import models.stocktakes.StocktakeItem;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.sql.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * BE-33: JDBC implementation for Stocktake Repository
 * Converts in-memory repository to SQL Server persistence
 */
@Singleton
public class JdbcStocktakeRepository implements StocktakeRepository {

    private final Database db;

    @Inject
    public JdbcStocktakeRepository(Database db) {
        this.db = db;
    }

    @Override
    public Stocktake save(Stocktake stocktake) {
        return db.withConnection(conn -> {
            try {
                if (stocktake.getId() == null) {
                    return insert(conn, stocktake);
                } else {
                    return update(conn, stocktake);
                }
            } catch (SQLException e) {
                throw new RuntimeException("Failed to save stocktake", e);
            }
        });
    }

    private Stocktake insert(Connection conn, Stocktake stocktake) throws SQLException {
        String sql = "INSERT INTO inventory.Stocktakes " +
                "(StocktakeCode, BranchId, CreatedBy, ApprovedBy, StartedAt, CompletedAt, Status) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)";
        
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, stocktake.getStocktakeCode());
            ps.setLong(2, stocktake.getBranchId());
            ps.setLong(3, stocktake.getCreatedBy());
            setNullableLong(ps, 4, stocktake.getCompletedBy());
            ps.setTimestamp(5, Timestamp.from(stocktake.getCreatedAt() != null ? 
                    stocktake.getCreatedAt() : Instant.now()));
            setNullableTimestamp(ps, 6, stocktake.getCompletedAt());
            ps.setString(7, stocktake.getStatus());
            
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    stocktake.setId(keys.getLong(1));
                }
            }
        }

        // Insert details
        if (stocktake.getItems() != null && !stocktake.getItems().isEmpty()) {
            insertDetails(conn, stocktake.getId(), stocktake.getItems());
        }

        return stocktake;
    }

    private void insertDetails(Connection conn, Long stocktakeId, List<StocktakeItem> items) throws SQLException {
        String sql = "INSERT INTO inventory.StocktakeDetails " +
                "(StocktakeId, LotId, SystemQuantity, ActualQuantity) " +
                "VALUES (?, ?, ?, ?)";
        
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (StocktakeItem item : items) {
                ps.setLong(1, stocktakeId);
                ps.setLong(2, item.getLotId());
                ps.setBigDecimal(3, BigDecimal.valueOf(item.getSystemQuantity()));
                if (item.getCountedQuantity() == null) {
                    ps.setNull(4, Types.DECIMAL);
                } else {
                    ps.setBigDecimal(4, BigDecimal.valueOf(item.getCountedQuantity()));
                }
                ps.addBatch();
            }
            ps.executeBatch();
            
            // Get generated keys
            try (ResultSet keys = ps.getGeneratedKeys()) {
                int index = 0;
                while (keys.next() && index < items.size()) {
                    items.get(index).setId(keys.getLong(1));
                    items.get(index).setStocktakeId(stocktakeId);
                    index++;
                }
            }
        }
    }

    private Stocktake update(Connection conn, Stocktake stocktake) throws SQLException {
        String sql = "UPDATE inventory.Stocktakes SET " +
                "Status = ?, ApprovedBy = ?, CompletedAt = ? WHERE StocktakeId = ?";
        
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, stocktake.getStatus());
            setNullableLong(ps, 2, stocktake.getCompletedBy());
            setNullableTimestamp(ps, 3, stocktake.getCompletedAt());
            ps.setLong(4, stocktake.getId());
            ps.executeUpdate();
        }

        // Update details if changed
        if (stocktake.getItems() != null) {
            updateDetails(conn, stocktake.getId(), stocktake.getItems());
        }

        return stocktake;
    }

    private void updateDetails(Connection conn, Long stocktakeId, List<StocktakeItem> items) throws SQLException {
        String sql = "UPDATE inventory.StocktakeDetails SET ActualQuantity = ? " +
                "WHERE StocktakeDetailId = ? AND StocktakeId = ?";
        
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (StocktakeItem item : items) {
                if (item.getId() != null && item.getCountedQuantity() != null) {
                    ps.setBigDecimal(1, BigDecimal.valueOf(item.getCountedQuantity()));
                    ps.setLong(2, item.getId());
                    ps.setLong(3, stocktakeId);
                    ps.addBatch();
                }
            }
            ps.executeBatch();
        }
    }

    @Override
    public Optional<Stocktake> findById(Long id) {
        return db.withConnection(conn -> {
            try {
                String sql = "SELECT s.StocktakeId, s.StocktakeCode, s.BranchId, s.CreatedBy, s.ApprovedBy, " +
                        "s.StartedAt, s.CompletedAt, s.Status " +
                        "FROM inventory.Stocktakes s WHERE s.StocktakeId = ?";
                
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setLong(1, id);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            Stocktake stocktake = mapStocktake(rs);
                            stocktake.setItems(findDetailsByStocktakeId(conn, id));
                            return Optional.of(stocktake);
                        }
                    }
                }
                return Optional.empty();
            } catch (SQLException e) {
                throw new RuntimeException("Failed to find stocktake by id", e);
            }
        });
    }

    @Override
    public List<Stocktake> findAll(Long branchId, String status) {
        return db.withConnection(conn -> {
            try {
                StringBuilder sql = new StringBuilder(
                        "SELECT s.StocktakeId, s.StocktakeCode, s.BranchId, s.CreatedBy, s.ApprovedBy, " +
                        "s.StartedAt, s.CompletedAt, s.Status " +
                        "FROM inventory.Stocktakes s WHERE 1=1");
                
                List<Object> params = new ArrayList<>();
                if (branchId != null) {
                    sql.append(" AND s.BranchId = ?");
                    params.add(branchId);
                }
                if (status != null && !status.isBlank()) {
                    sql.append(" AND s.Status = ?");
                    params.add(status);
                }
                sql.append(" ORDER BY s.StartedAt DESC");

                try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                    setParameters(ps, params);
                    try (ResultSet rs = ps.executeQuery()) {
                        List<Stocktake> stocktakes = new ArrayList<>();
                        while (rs.next()) {
                            Stocktake stocktake = mapStocktake(rs);
                            stocktake.setItems(findDetailsByStocktakeId(conn, stocktake.getId()));
                            stocktakes.add(stocktake);
                        }
                        return stocktakes;
                    }
                }
            } catch (SQLException e) {
                throw new RuntimeException("Failed to find stocktakes", e);
            }
        });
    }

    private List<StocktakeItem> findDetailsByStocktakeId(Connection conn, Long stocktakeId) throws SQLException {
        String sql = "SELECT d.StocktakeDetailId, d.StocktakeId, d.LotId, d.SystemQuantity, d.ActualQuantity, " +
                "l.DrugId, l.LotNumber " +
                "FROM inventory.StocktakeDetails d " +
                "JOIN inventory.DrugLots l ON l.LotId = d.LotId " +
                "WHERE d.StocktakeId = ?";
        
        List<StocktakeItem> items = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, stocktakeId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    StocktakeItem item = new StocktakeItem();
                    item.setId(rs.getLong("StocktakeDetailId"));
                    item.setStocktakeId(rs.getLong("StocktakeId"));
                    item.setLotId(rs.getLong("LotId"));
                    item.setDrugId(rs.getLong("DrugId"));
                    item.setLotNumber(rs.getString("LotNumber"));
                    item.setSystemQuantity(rs.getBigDecimal("SystemQuantity").intValue());
                    BigDecimal actualQty = rs.getBigDecimal("ActualQuantity");
                    item.setCountedQuantity(rs.wasNull() ? null : actualQty.intValue());
                    if (item.getCountedQuantity() != null) {
                        item.setDiscrepancy(item.getCountedQuantity() - item.getSystemQuantity());
                    }
                    items.add(item);
                }
            }
        }
        return items;
    }

    @Override
    public List<BranchLotSnapshot> findBranchLotSnapshots(Long branchId) {
        return db.withConnection(conn -> {
            try {
                String sql = "SELECT l.DrugId, l.LotId, l.LotNumber, ISNULL(s.QuantityBase, 0) AS CurrentQuantity " +
                        "FROM inventory.DrugLots l " +
                        "LEFT JOIN inventory.StockByLot s ON s.LotId = l.LotId " +
                        "WHERE l.BranchId = ? AND l.IsBlocked = 0 " +
                        "ORDER BY l.DrugId, l.LotNumber";
                
                List<BranchLotSnapshot> snapshots = new ArrayList<>();
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setLong(1, branchId);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            BranchLotSnapshot snapshot = new BranchLotSnapshot(
                                    rs.getLong("DrugId"),
                                    rs.getLong("LotId"),
                                    rs.getString("LotNumber"),
                                    rs.getBigDecimal("CurrentQuantity").intValue()
                            );
                            snapshots.add(snapshot);
                        }
                    }
                }
                return snapshots;
            } catch (SQLException e) {
                throw new RuntimeException("Failed to find branch lot snapshots", e);
            }
        });
    }

    @Override
    public Optional<BranchLotSnapshot> findBranchLotSnapshot(Long branchId, Long lotId) {
        return db.withConnection(conn -> {
            try {
                String sql = "SELECT l.DrugId, l.LotId, l.LotNumber, ISNULL(s.QuantityBase, 0) AS CurrentQuantity " +
                        "FROM inventory.DrugLots l " +
                        "LEFT JOIN inventory.StockByLot s ON s.LotId = l.LotId " +
                        "WHERE l.BranchId = ? AND l.LotId = ?";
                
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setLong(1, branchId);
                    ps.setLong(2, lotId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            BranchLotSnapshot snapshot = new BranchLotSnapshot(
                                    rs.getLong("DrugId"),
                                    rs.getLong("LotId"),
                                    rs.getString("LotNumber"),
                                    rs.getBigDecimal("CurrentQuantity").intValue()
                            );
                            return Optional.of(snapshot);
                        }
                    }
                }
                return Optional.empty();
            } catch (SQLException e) {
                throw new RuntimeException("Failed to find branch lot snapshot", e);
            }
        });
    }

    @Override
    public int adjustBranchLotStock(Long branchId, Long drugId, Long lotId, int newQuantity) {
        return db.withConnection(conn -> {
            try {
                String updateSql = "UPDATE inventory.StockByLot SET QuantityBase = ?, UpdatedAt = SYSDATETIME() " +
                        "WHERE LotId = ?";
                
                try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                    ps.setBigDecimal(1, BigDecimal.valueOf(newQuantity));
                    ps.setLong(2, lotId);
                    
                    int updated = ps.executeUpdate();
                    if (updated == 0) {
                        String insertSql = "INSERT INTO inventory.StockByLot (LotId, QuantityBase) VALUES (?, ?)";
                        try (PreparedStatement insertPs = conn.prepareStatement(insertSql)) {
                            insertPs.setLong(1, lotId);
                            insertPs.setBigDecimal(2, BigDecimal.valueOf(newQuantity));
                            insertPs.executeUpdate();
                        }
                    }
                }
                return newQuantity;
            } catch (SQLException e) {
                throw new RuntimeException("Failed to adjust branch lot stock", e);
            }
        });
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
            String note) {
        db.withConnection(conn -> {
            try {
                // Get unit cost from lot
                String costSql = "SELECT UnitCostBase FROM inventory.DrugLots WHERE LotId = ?";
                BigDecimal unitCost = BigDecimal.ZERO;
                
                try (PreparedStatement ps = conn.prepareStatement(costSql)) {
                    ps.setLong(1, lotId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            unitCost = rs.getBigDecimal("UnitCostBase");
                        }
                    }
                }

                // Insert into StockLedger
                String sql = "INSERT INTO inventory.StockLedger " +
                        "(BranchId, DrugId, LotId, MovementType, QuantityChange, BalanceAfter, " +
                        "UnitCostBase, ReferenceType, ReferenceId, ReferenceCode, Note, UserId, MovedAt) " +
                        "VALUES (?, ?, ?, 'STOCKTAKE', ?, ?, ?, 'STOCKTAKE', ?, ?, ?, ?, SYSDATETIME())";
                
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setLong(1, branchId);
                    ps.setLong(2, drugId);
                    ps.setLong(3, lotId);
                    ps.setBigDecimal(4, BigDecimal.valueOf(quantityChange));
                    ps.setBigDecimal(5, BigDecimal.valueOf(balanceAfter));
                    ps.setBigDecimal(6, unitCost);
                    ps.setLong(7, referenceId);
                    ps.setString(8, "STOCKTAKE-" + referenceId);
                    ps.setString(9, note);
                    ps.setLong(10, userId);
                    ps.executeUpdate();
                }
            } catch (SQLException e) {
                throw new RuntimeException("Failed to record stocktake ledger", e);
            }
        });
    }

    private Stocktake mapStocktake(ResultSet rs) throws SQLException {
        Stocktake stocktake = new Stocktake();
        stocktake.setId(rs.getLong("StocktakeId"));
        stocktake.setStocktakeCode(rs.getString("StocktakeCode"));
        stocktake.setBranchId(rs.getLong("BranchId"));
        stocktake.setCreatedBy(rs.getLong("CreatedBy"));
        stocktake.setCompletedBy(getNullableLong(rs, "ApprovedBy"));
        stocktake.setCreatedAt(rs.getTimestamp("StartedAt").toInstant());
        Timestamp completed = rs.getTimestamp("CompletedAt");
        stocktake.setCompletedAt(completed == null ? null : completed.toInstant());
        stocktake.setStatus(rs.getString("Status"));
        return stocktake;
    }

    private void setNullableLong(PreparedStatement ps, int index, Long value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.BIGINT);
        } else {
            ps.setLong(index, value);
        }
    }

    private void setNullableTimestamp(PreparedStatement ps, int index, Instant value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.TIMESTAMP);
        } else {
            ps.setTimestamp(index, Timestamp.from(value));
        }
    }

    private Long getNullableLong(ResultSet rs, String column) throws SQLException {
        long value = rs.getLong(column);
        return rs.wasNull() ? null : value;
    }

    private void setParameters(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            ps.setObject(i + 1, params.get(i));
        }
    }
}
