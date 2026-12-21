package repositories.alerts;

import models.alerts.LowStockAlert;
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
 * BE-35: JDBC implementation for Low Stock Alert Repository
 * Converts in-memory repository to SQL Server persistence
 */
@Singleton
public class JdbcLowStockAlertRepository implements LowStockAlertRepository {

    private final Database db;

    @Inject
    public JdbcLowStockAlertRepository(Database db) {
        this.db = db;
    }

    @Override
    public LowStockAlert save(LowStockAlert alert) {
        return db.withConnection(conn -> {
            try {
                if (alert.getId() == null) {
                    return insert(conn, alert);
                } else {
                    return update(conn, alert);
                }
            } catch (SQLException e) {
                throw new RuntimeException("Failed to save low stock alert", e);
            }
        });
    }

    private LowStockAlert insert(Connection conn, LowStockAlert alert) throws SQLException {
        String sql = "INSERT INTO inventory.LowStockAlerts " +
                "(AlertCode, BranchId, DrugId, DrugName, LotId, LotNumber, CurrentQuantity, MinThreshold, " +
                "Severity, Status, Note, ResolvedBy, DetectedAt, UpdatedAt, ResolvedAt) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, alert.getAlertCode());
            ps.setLong(2, alert.getBranchId());
            ps.setLong(3, alert.getDrugId());
            ps.setString(4, alert.getDrugName());
            ps.setLong(5, alert.getLotId());
            ps.setString(6, alert.getLotNumber());
            ps.setBigDecimal(7, BigDecimal.valueOf(alert.getCurrentQuantity()));
            ps.setBigDecimal(8, BigDecimal.valueOf(alert.getMinThreshold()));
            ps.setString(9, alert.getSeverity());
            ps.setString(10, alert.getStatus());
            ps.setString(11, alert.getNote());
            setNullableLong(ps, 12, alert.getResolvedBy());
            ps.setTimestamp(13, Timestamp.from(alert.getDetectedAt() != null ? 
                    alert.getDetectedAt() : Instant.now()));
            ps.setTimestamp(14, Timestamp.from(alert.getUpdatedAt() != null ? 
                    alert.getUpdatedAt() : Instant.now()));
            setNullableTimestamp(ps, 15, alert.getResolvedAt());
            
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    alert.setId(keys.getLong(1));
                }
            }
        }
        return alert;
    }

    private LowStockAlert update(Connection conn, LowStockAlert alert) throws SQLException {
        String sql = "UPDATE inventory.LowStockAlerts SET " +
                "CurrentQuantity = ?, Status = ?, Note = ?, ResolvedBy = ?, " +
                "UpdatedAt = ?, ResolvedAt = ? WHERE AlertId = ?";
        
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, BigDecimal.valueOf(alert.getCurrentQuantity()));
            ps.setString(2, alert.getStatus());
            ps.setString(3, alert.getNote());
            setNullableLong(ps, 4, alert.getResolvedBy());
            ps.setTimestamp(5, Timestamp.from(alert.getUpdatedAt() != null ? 
                    alert.getUpdatedAt() : Instant.now()));
            setNullableTimestamp(ps, 6, alert.getResolvedAt());
            ps.setLong(7, alert.getId());
            ps.executeUpdate();
        }
        return alert;
    }

    @Override
    public Optional<LowStockAlert> findById(Long id) {
        return db.withConnection(conn -> {
            try {
                String sql = "SELECT a.AlertId, a.AlertCode, a.BranchId, a.DrugId, a.DrugName, a.LotId, a.LotNumber, " +
                        "a.CurrentQuantity, a.MinThreshold, a.Severity, a.Status, a.Note, a.ResolvedBy, " +
                        "a.DetectedAt, a.UpdatedAt, a.ResolvedAt " +
                        "FROM inventory.LowStockAlerts a WHERE a.AlertId = ?";
                
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setLong(1, id);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            return Optional.of(mapAlert(rs));
                        }
                    }
                }
                return Optional.empty();
            } catch (SQLException e) {
                throw new RuntimeException("Failed to find low stock alert by id", e);
            }
        });
    }

    @Override
    public Optional<LowStockAlert> findOpenByBranchAndLot(Long branchId, Long lotId) {
        return db.withConnection(conn -> {
            try {
                String sql = "SELECT a.AlertId, a.AlertCode, a.BranchId, a.DrugId, a.DrugName, a.LotId, a.LotNumber, " +
                        "a.CurrentQuantity, a.MinThreshold, a.Severity, a.Status, a.Note, a.ResolvedBy, " +
                        "a.DetectedAt, a.UpdatedAt, a.ResolvedAt " +
                        "FROM inventory.LowStockAlerts a " +
                        "WHERE a.BranchId = ? AND a.LotId = ? AND a.Status = 'OPEN'";
                
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setLong(1, branchId);
                    ps.setLong(2, lotId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            return Optional.of(mapAlert(rs));
                        }
                    }
                }
                return Optional.empty();
            } catch (SQLException e) {
                throw new RuntimeException("Failed to find open alert", e);
            }
        });
    }

    @Override
    public List<LowStockAlert> findAll(Long branchId, String status, String severity) {
        return db.withConnection(conn -> {
            try {
                StringBuilder sql = new StringBuilder(
                        "SELECT a.AlertId, a.AlertCode, a.BranchId, a.DrugId, a.DrugName, a.LotId, a.LotNumber, " +
                        "a.CurrentQuantity, a.MinThreshold, a.Severity, a.Status, a.Note, a.ResolvedBy, " +
                        "a.DetectedAt, a.UpdatedAt, a.ResolvedAt " +
                        "FROM inventory.LowStockAlerts a WHERE 1=1");
                
                List<Object> params = new ArrayList<>();
                if (branchId != null) {
                    sql.append(" AND a.BranchId = ?");
                    params.add(branchId);
                }
                if (status != null && !status.isBlank()) {
                    sql.append(" AND a.Status = ?");
                    params.add(status);
                }
                if (severity != null && !severity.isBlank()) {
                    sql.append(" AND a.Severity = ?");
                    params.add(severity);
                }
                sql.append(" ORDER BY a.DetectedAt DESC");

                try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                    setParameters(ps, params);
                    try (ResultSet rs = ps.executeQuery()) {
                        List<LowStockAlert> alerts = new ArrayList<>();
                        while (rs.next()) {
                            alerts.add(mapAlert(rs));
                        }
                        return alerts;
                    }
                }
            } catch (SQLException e) {
                throw new RuntimeException("Failed to find low stock alerts", e);
            }
        });
    }

    @Override
    public long nextSequenceForToday(String datePrefix) {
        return db.withConnection(conn -> {
            try {
                // Use SQL Server sequence
                String sql = "SELECT NEXT VALUE FOR inventory.LowStockAlertSequence";
                try (Statement stmt = conn.createStatement();
                     ResultSet rs = stmt.executeQuery(sql)) {
                    if (rs.next()) {
                        return rs.getLong(1);
                    }
                }
                return 1L;
            } catch (SQLException e) {
                throw new RuntimeException("Failed to get next sequence", e);
            }
        });
    }

    @Override
    public List<StockThresholdRecord> findStockRecords(Long branchId) {
        return db.withConnection(conn -> {
            try {
                StringBuilder sql = new StringBuilder(
                        "SELECT l.BranchId, l.DrugId, d.DrugName, l.LotId, l.LotNumber, " +
                        "ISNULL(s.QuantityBase, 0) AS CurrentQuantity, " +
                        "ISNULL(bd.MinimumStock, 0) AS MinThreshold " +
                        "FROM inventory.DrugLots l " +
                        "JOIN catalog.Drugs d ON d.DrugId = l.DrugId " +
                        "LEFT JOIN inventory.StockByLot s ON s.LotId = l.LotId " +
                        "LEFT JOIN catalog.BranchDrugSettings bd ON bd.BranchId = l.BranchId AND bd.DrugId = l.DrugId " +
                        "WHERE l.IsBlocked = 0");
                
                List<Object> params = new ArrayList<>();
                if (branchId != null) {
                    sql.append(" AND l.BranchId = ?");
                    params.add(branchId);
                }
                sql.append(" ORDER BY l.BranchId, l.DrugId, l.LotNumber");

                try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                    setParameters(ps, params);
                    try (ResultSet rs = ps.executeQuery()) {
                        List<StockThresholdRecord> records = new ArrayList<>();
                        while (rs.next()) {
                            StockThresholdRecord record = new StockThresholdRecord(
                                    rs.getLong("BranchId"),
                                    rs.getLong("DrugId"),
                                    rs.getString("DrugName"),
                                    rs.getLong("LotId"),
                                    rs.getString("LotNumber"),
                                    rs.getBigDecimal("CurrentQuantity").intValue(),
                                    rs.getBigDecimal("MinThreshold").intValue()
                            );
                            records.add(record);
                        }
                        return records;
                    }
                }
            } catch (SQLException e) {
                throw new RuntimeException("Failed to find stock records", e);
            }
        });
    }

    @Override
    public Optional<StockThresholdRecord> findStockRecord(Long branchId, Long lotId) {
        return db.withConnection(conn -> {
            try {
                String sql = "SELECT l.BranchId, l.DrugId, d.DrugName, l.LotId, l.LotNumber, " +
                        "ISNULL(s.QuantityBase, 0) AS CurrentQuantity, " +
                        "ISNULL(bd.MinimumStock, 0) AS MinThreshold " +
                        "FROM inventory.DrugLots l " +
                        "JOIN catalog.Drugs d ON d.DrugId = l.DrugId " +
                        "LEFT JOIN inventory.StockByLot s ON s.LotId = l.LotId " +
                        "LEFT JOIN catalog.BranchDrugSettings bd ON bd.BranchId = l.BranchId AND bd.DrugId = l.DrugId " +
                        "WHERE l.BranchId = ? AND l.LotId = ?";
                
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setLong(1, branchId);
                    ps.setLong(2, lotId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            StockThresholdRecord record = new StockThresholdRecord(
                                    rs.getLong("BranchId"),
                                    rs.getLong("DrugId"),
                                    rs.getString("DrugName"),
                                    rs.getLong("LotId"),
                                    rs.getString("LotNumber"),
                                    rs.getBigDecimal("CurrentQuantity").intValue(),
                                    rs.getBigDecimal("MinThreshold").intValue()
                            );
                            return Optional.of(record);
                        }
                    }
                }
                return Optional.empty();
            } catch (SQLException e) {
                throw new RuntimeException("Failed to find stock record", e);
            }
        });
    }

    @Override
    public void updateMinThreshold(Long branchId, Long lotId, int newThreshold) {
        db.withConnection(conn -> {
            try {
                // Get drugId from lot
                String getDrugSql = "SELECT DrugId FROM inventory.DrugLots WHERE LotId = ?";
                Long drugId = null;
                
                try (PreparedStatement ps = conn.prepareStatement(getDrugSql)) {
                    ps.setLong(1, lotId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            drugId = rs.getLong("DrugId");
                        }
                    }
                }

                if (drugId == null) {
                    throw new IllegalArgumentException("Lot not found: " + lotId);
                }

                // Update BranchDrugSettings
                String updateSql = "UPDATE catalog.BranchDrugSettings SET MinimumStock = ? " +
                        "WHERE BranchId = ? AND DrugId = ?";
                
                try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                    ps.setBigDecimal(1, BigDecimal.valueOf(newThreshold));
                    ps.setLong(2, branchId);
                    ps.setLong(3, drugId);
                    
                    int updated = ps.executeUpdate();
                    if (updated == 0) {
                        throw new IllegalStateException(
                                "BranchDrugSettings not found for branch=" + branchId + ", drug=" + drugId);
                    }
                }
            } catch (SQLException e) {
                throw new RuntimeException("Failed to update min threshold", e);
            }
        });
    }

    private LowStockAlert mapAlert(ResultSet rs) throws SQLException {
        LowStockAlert alert = new LowStockAlert();
        alert.setId(rs.getLong("AlertId"));
        alert.setAlertCode(rs.getString("AlertCode"));
        alert.setBranchId(rs.getLong("BranchId"));
        alert.setDrugId(rs.getLong("DrugId"));
        alert.setDrugName(rs.getString("DrugName"));
        alert.setLotId(rs.getLong("LotId"));
        alert.setLotNumber(rs.getString("LotNumber"));
        alert.setCurrentQuantity(rs.getBigDecimal("CurrentQuantity").intValue());
        alert.setMinThreshold(rs.getBigDecimal("MinThreshold").intValue());
        alert.setSeverity(rs.getString("Severity"));
        alert.setStatus(rs.getString("Status"));
        alert.setNote(rs.getString("Note"));
        alert.setResolvedBy(getNullableLong(rs, "ResolvedBy"));
        alert.setDetectedAt(rs.getTimestamp("DetectedAt").toInstant());
        alert.setUpdatedAt(rs.getTimestamp("UpdatedAt").toInstant());
        Timestamp resolved = rs.getTimestamp("ResolvedAt");
        alert.setResolvedAt(resolved == null ? null : resolved.toInstant());
        return alert;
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
