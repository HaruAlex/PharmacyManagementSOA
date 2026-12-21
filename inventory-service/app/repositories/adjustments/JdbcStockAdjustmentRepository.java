package repositories.adjustments;

import models.adjustments.StockAdjustment;
import models.adjustments.StockAdjustmentItem;
import models.adjustments.StockAdjustmentLedgerResponse;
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
 * BE-34: JDBC implementation for Stock Adjustment Repository  
 * Converts in-memory repository to SQL Server persistence
 */
@Singleton
public class JdbcStockAdjustmentRepository implements StockAdjustmentRepository {

    private final Database db;

    @Inject
    public JdbcStockAdjustmentRepository(Database db) {
        this.db = db;
    }

    @Override
    public StockAdjustment save(StockAdjustment adjustment) {
        return db.withConnection(conn -> {
            try {
                if (adjustment.getId() == null) {
                    return insert(conn, adjustment);
                } else {
                    return update(conn, adjustment);
                }
            } catch (SQLException e) {
                throw new RuntimeException("Failed to save stock adjustment", e);
            }
        });
    }

    private StockAdjustment insert(Connection conn, StockAdjustment adjustment) throws SQLException {
        String sql = "INSERT INTO inventory.StockAdjustments " +
                "(AdjustmentCode, BranchId, CreatedBy, ApprovedBy, AdjustmentDate, Status, Reason, Note) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, adjustment.getAdjustmentCode());
            ps.setLong(2, adjustment.getBranchId());
            ps.setLong(3, adjustment.getCreatedBy());
            setNullableLong(ps, 4, adjustment.getApprovedBy());
            ps.setTimestamp(5, adjustment.getCreatedAt() == null ? 
                    Timestamp.from(Instant.now()) : Timestamp.from(adjustment.getCreatedAt()));
            ps.setString(6, adjustment.getStatus());
            ps.setString(7, adjustment.getReason());
            ps.setString(8, adjustment.getNote());
            
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    adjustment.setId(keys.getLong(1));
                }
            }
        }

        // Insert details
        if (adjustment.getItems() != null && !adjustment.getItems().isEmpty()) {
            insertDetails(conn, adjustment.getId(), adjustment.getItems());
        }

        return adjustment;
    }

    private void insertDetails(Connection conn, Long adjustmentId, List<StockAdjustmentItem> items) throws SQLException {
        String sql = "INSERT INTO inventory.StockAdjustmentDetails " +
                "(AdjustmentId, LotId, OldQuantity, NewQuantity, Reason) " +
                "VALUES (?, ?, ?, ?, ?)";
        
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (StockAdjustmentItem item : items) {
                ps.setLong(1, adjustmentId);
                ps.setLong(2, item.getLotId());
                ps.setBigDecimal(3, BigDecimal.valueOf(item.getBeforeQuantity()));
                ps.setBigDecimal(4, BigDecimal.valueOf(item.getAfterQuantity()));
                ps.setString(5, item.getReason());
                ps.addBatch();
            }
            ps.executeBatch();
            
            // Get generated keys
            try (ResultSet keys = ps.getGeneratedKeys()) {
                int index = 0;
                while (keys.next() && index < items.size()) {
                    items.get(index).setId(keys.getLong(1));
                    items.get(index).setAdjustmentId(adjustmentId);
                    index++;
                }
            }
        }
    }

    private StockAdjustment update(Connection conn, StockAdjustment adjustment) throws SQLException {
        String sql = "UPDATE inventory.StockAdjustments SET " +
                "Status = ?, ApprovedBy = ?, Note = ? WHERE AdjustmentId = ?";
        
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, adjustment.getStatus());
            setNullableLong(ps, 2, adjustment.getApprovedBy());
            ps.setString(3, adjustment.getNote());
            ps.setLong(4, adjustment.getId());
            ps.executeUpdate();
        }

        return adjustment;
    }

    @Override
    public Optional<StockAdjustment> findById(Long id) {
        return db.withConnection(conn -> {
            try {
                String sql = "SELECT a.AdjustmentId, a.AdjustmentCode, a.BranchId, a.CreatedBy, a.ApprovedBy, " +
                        "a.AdjustmentDate, a.Status, a.Reason, a.Note " +
                        "FROM inventory.StockAdjustments a WHERE a.AdjustmentId = ?";
                
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setLong(1, id);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            StockAdjustment adjustment = mapAdjustment(rs);
                            adjustment.setItems(findDetailsByAdjustmentId(conn, id));
                            return Optional.of(adjustment);
                        }
                    }
                }
                return Optional.empty();
            } catch (SQLException e) {
                throw new RuntimeException("Failed to find stock adjustment by id", e);
            }
        });
    }

    @Override
    public List<StockAdjustment> findAll(Long branchId, String status) {
        return db.withConnection(conn -> {
            try {
                StringBuilder sql = new StringBuilder(
                        "SELECT a.AdjustmentId, a.AdjustmentCode, a.BranchId, a.CreatedBy, a.ApprovedBy, " +
                        "a.AdjustmentDate, a.Status, a.Reason, a.Note " +
                        "FROM inventory.StockAdjustments a WHERE 1=1");
                
                List<Object> params = new ArrayList<>();
                if (branchId != null) {
                    sql.append(" AND a.BranchId = ?");
                    params.add(branchId);
                }
                if (status != null && !status.isBlank()) {
                    sql.append(" AND a.Status = ?");
                    params.add(status);
                }
                sql.append(" ORDER BY a.AdjustmentDate DESC");

                try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                    setParameters(ps, params);
                    try (ResultSet rs = ps.executeQuery()) {
                        List<StockAdjustment> adjustments = new ArrayList<>();
                        while (rs.next()) {
                            StockAdjustment adjustment = mapAdjustment(rs);
                            adjustment.setItems(findDetailsByAdjustmentId(conn, adjustment.getId()));
                            adjustments.add(adjustment);
                        }
                        return adjustments;
                    }
                }
            } catch (SQLException e) {
                throw new RuntimeException("Failed to find stock adjustments", e);
            }
        });
    }

    private List<StockAdjustmentItem> findDetailsByAdjustmentId(Connection conn, Long adjustmentId) throws SQLException {
        String sql = "SELECT d.AdjustmentDetailId, d.AdjustmentId, d.LotId, d.OldQuantity, d.NewQuantity, " +
                "d.DeltaQuantity, d.Reason, l.DrugId, l.LotNumber " +
                "FROM inventory.StockAdjustmentDetails d " +
                "JOIN inventory.DrugLots l ON l.LotId = d.LotId " +
                "WHERE d.AdjustmentId = ?";
        
        List<StockAdjustmentItem> items = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, adjustmentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    StockAdjustmentItem item = new StockAdjustmentItem();
                    item.setId(rs.getLong("AdjustmentDetailId"));
                    item.setAdjustmentId(rs.getLong("AdjustmentId"));
                    item.setLotId(rs.getLong("LotId"));
                    item.setDrugId(rs.getLong("DrugId"));
                    item.setLotNumber(rs.getString("LotNumber"));
                    item.setBeforeQuantity(rs.getBigDecimal("OldQuantity").intValue());
                    item.setAfterQuantity(rs.getBigDecimal("NewQuantity").intValue());
                    item.setAdjustmentQuantity(rs.getBigDecimal("DeltaQuantity").intValue());
                    item.setReason(rs.getString("Reason"));
                    items.add(item);
                }
            }
        }
        return items;
    }

    @Override
    public long nextSequenceForToday(String datePrefix) {
        return db.withConnection(conn -> {
            try {
                String sql = "SELECT ISNULL(MAX(CAST(SUBSTRING(AdjustmentCode, ? + 1, LEN(AdjustmentCode)) AS BIGINT)), 0) " +
                        "FROM inventory.StockAdjustments WHERE AdjustmentCode LIKE ?";
                
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    int prefixLen = "DC-".length() + datePrefix.length() + 1;
                    ps.setInt(1, prefixLen);
                    ps.setString(2, "DC-" + datePrefix + "-%");
                    
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            return rs.getLong(1) + 1;
                        }
                    }
                }
                return 1L;
            } catch (SQLException e) {
                throw new RuntimeException("Failed to get next sequence", e);
            }
        });
    }

    @Override
    public Optional<BranchLotStock> findBranchLotStock(Long branchId, Long lotId) {
        return db.withConnection(conn -> {
            try {
                String sql = "SELECT l.BranchId, l.DrugId, l.LotId, l.LotNumber, " +
                        "ISNULL(s.QuantityBase, 0) AS CurrentQuantity " +
                        "FROM inventory.DrugLots l " +
                        "LEFT JOIN inventory.StockByLot s ON s.LotId = l.LotId " +
                        "WHERE l.BranchId = ? AND l.LotId = ?";
                
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setLong(1, branchId);
                    ps.setLong(2, lotId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            BranchLotStock stock = new BranchLotStock(
                                    rs.getLong("BranchId"),
                                    rs.getLong("DrugId"),
                                    rs.getLong("LotId"),
                                    rs.getString("LotNumber"),
                                    rs.getBigDecimal("CurrentQuantity").intValue()
                            );
                            return Optional.of(stock);
                        }
                    }
                }
                return Optional.empty();
            } catch (SQLException e) {
                throw new RuntimeException("Failed to find branch lot stock", e);
            }
        });
    }

    @Override
    public void updateBranchLotQuantity(Long branchId, Long lotId, int newQuantity) {
        db.withConnection(conn -> {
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
            } catch (SQLException e) {
                throw new RuntimeException("Failed to update branch lot quantity", e);
            }
        });
    }

    @Override
    public void recordAdjustmentLedger(Long adjustmentId, Long branchId, Long drugId, Long lotId, 
                                       int deltaQuantity, String reason) {
        // Integration with StockLedgerService happens at service layer
    }

    @Override
    public StockAdjustmentLedgerResponse.StockLedgerRecord saveLedgerRecord(
            StockAdjustmentLedgerResponse.StockLedgerRecord record) {
        return db.withConnection(conn -> {
            try {
                String sql = "INSERT INTO inventory.StockLedger " +
                        "(BranchId, DrugId, LotId, MovementType, QuantityChange, BalanceAfter, " +
                        "UnitCostBase, ReferenceType, ReferenceId, ReferenceCode, Note, UserId, MovedAt) " +
                        "VALUES (?, ?, ?, ?, ?, ?, 0, ?, ?, ?, ?, ?, ?)";
                
                try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setLong(1, record.getBranchId());
                    ps.setLong(2, record.getDrugId());
                    ps.setLong(3, record.getLotId());
                    ps.setString(4, record.getMovementType());
                    ps.setBigDecimal(5, BigDecimal.valueOf(record.getDeltaQuantity()));
                    ps.setBigDecimal(6, BigDecimal.valueOf(record.getBalanceAfter()));
                    ps.setString(7, record.getReferenceType());
                    ps.setLong(8, record.getAdjustmentId());
                    ps.setString(9, record.getAdjustmentCode());
                    ps.setString(10, record.getReason());
                    ps.setLong(11, record.getCreatedBy());
                    ps.setTimestamp(12, Timestamp.from(record.getCreatedAt() != null ? 
                            record.getCreatedAt() : Instant.now()));
                    
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) {
                            record.setId(keys.getLong(1));
                        }
                    }
                }
                return record;
            } catch (SQLException e) {
                throw new RuntimeException("Failed to save ledger record", e);
            }
        });
    }

    @Override
    public List<StockAdjustmentLedgerResponse.StockLedgerRecord> findLedgerByAdjustmentId(Long adjustmentId) {
        return db.withConnection(conn -> {
            try {
                String sql = "SELECT LedgerId, BranchId, DrugId, LotId, MovementType, QuantityChange, " +
                        "BalanceAfter, ReferenceType, ReferenceId, ReferenceCode, " +
                        "Note, UserId, MovedAt " +
                        "FROM inventory.StockLedger " +
                        "WHERE ReferenceType = 'STOCK_ADJUSTMENT' AND ReferenceId = ? " +
                        "ORDER BY MovedAt";
                
                List<StockAdjustmentLedgerResponse.StockLedgerRecord> records = new ArrayList<>();
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setLong(1, adjustmentId);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            StockAdjustmentLedgerResponse.StockLedgerRecord record = 
                                    new StockAdjustmentLedgerResponse.StockLedgerRecord();
                            record.setId(rs.getLong("LedgerId"));
                            record.setBranchId(rs.getLong("BranchId"));
                            record.setDrugId(rs.getLong("DrugId"));
                            record.setLotId(rs.getLong("LotId"));
                            record.setMovementType(rs.getString("MovementType"));
                            record.setDeltaQuantity(rs.getBigDecimal("QuantityChange").intValue());
                            record.setBalanceAfter(rs.getBigDecimal("BalanceAfter").intValue());
                            record.setReferenceType(rs.getString("ReferenceType"));
                            record.setAdjustmentId(rs.getLong("ReferenceId"));
                            record.setAdjustmentCode(rs.getString("ReferenceCode"));
                            record.setReason(rs.getString("Note"));
                            record.setCreatedBy(rs.getLong("UserId"));
                            record.setCreatedAt(rs.getTimestamp("MovedAt").toInstant());
                            records.add(record);
                        }
                    }
                }
                return records;
            } catch (SQLException e) {
                throw new RuntimeException("Failed to find ledger by adjustment id", e);
            }
        });
    }

    private StockAdjustment mapAdjustment(ResultSet rs) throws SQLException {
        StockAdjustment adjustment = new StockAdjustment();
        adjustment.setId(rs.getLong("AdjustmentId"));
        adjustment.setAdjustmentCode(rs.getString("AdjustmentCode"));
        adjustment.setBranchId(rs.getLong("BranchId"));
        adjustment.setCreatedBy(rs.getLong("CreatedBy"));
        adjustment.setApprovedBy(getNullableLong(rs, "ApprovedBy"));
        adjustment.setCreatedAt(rs.getTimestamp("AdjustmentDate").toInstant());
        adjustment.setStatus(rs.getString("Status"));
        adjustment.setReason(rs.getString("Reason"));
        adjustment.setNote(rs.getString("Note"));
        return adjustment;
    }

    private void setNullableLong(PreparedStatement ps, int index, Long value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.BIGINT);
        } else {
            ps.setLong(index, value);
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
