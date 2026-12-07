package repositories.expiry;

import models.expiry.ExpiryAlert;
import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Singleton
public class JdbcExpiryAlertRepository implements ExpiryAlertRepository {

    private static final String LOT_SELECT =
            "SELECT l.BranchId, l.DrugId, d.DrugName, l.LotId, l.LotNumber, l.ExpiryDate, " +
            "COALESCE(s.QuantityBase, 0) AS RemainingQuantity, COALESCE(cfg.WarningDays, 90) AS WarningDays " +
            "FROM inventory.DrugLots l " +
            "JOIN catalog.Drugs d ON d.DrugId = l.DrugId " +
            "LEFT JOIN inventory.StockByLot s ON s.LotId = l.LotId " +
            "LEFT JOIN inventory.ExpiryAlertSettings cfg ON cfg.BranchId = l.BranchId AND cfg.LotId = l.LotId ";

    private static final String ALERT_COLUMNS =
            "AlertId, AlertCode, BranchId, DrugId, DrugName, LotId, LotNumber, ExpiryDate, " +
            "DaysRemaining, RemainingQuantity, Severity, Status, Note, ResolvedBy, DetectedAt, UpdatedAt, ResolvedAt";

    private final Database database;

    @Inject
    public JdbcExpiryAlertRepository(Database database) {
        this.database = database;
    }

    @Override
    public ExpiryAlert save(ExpiryAlert alert) {
        String insertSql = "INSERT INTO inventory.ExpiryAlerts " +
                "(AlertCode, BranchId, DrugId, DrugName, LotId, LotNumber, ExpiryDate, DaysRemaining, " +
                "RemainingQuantity, Severity, Status, Note, ResolvedBy, DetectedAt, UpdatedAt, ResolvedAt) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        String updateSql = "UPDATE inventory.ExpiryAlerts SET AlertCode = ?, BranchId = ?, DrugId = ?, " +
                "DrugName = ?, LotId = ?, LotNumber = ?, ExpiryDate = ?, DaysRemaining = ?, " +
                "RemainingQuantity = ?, Severity = ?, Status = ?, Note = ?, ResolvedBy = ?, " +
                "DetectedAt = ?, UpdatedAt = ?, ResolvedAt = ? WHERE AlertId = ?";

        try (Connection connection = database.getConnection()) {
            if (alert.getId() == null) {
                try (PreparedStatement statement = connection.prepareStatement(
                        insertSql, Statement.RETURN_GENERATED_KEYS)) {
                    bindAlert(statement, alert);
                    statement.executeUpdate();
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("SQL Server không trả về AlertId vừa tạo");
                        }
                        alert.setId(keys.getLong(1));
                    }
                }
            } else {
                try (PreparedStatement statement = connection.prepareStatement(updateSql)) {
                    bindAlert(statement, alert);
                    statement.setLong(17, alert.getId());
                    if (statement.executeUpdate() != 1) {
                        throw new IllegalStateException("Không tìm thấy cảnh báo cận date #" + alert.getId());
                    }
                }
            }
            return alert;
        } catch (SQLException e) {
            throw databaseFailure("lưu cảnh báo cận date", e);
        }
    }

    @Override
    public Optional<ExpiryAlert> findById(Long id) {
        return queryOne("SELECT " + ALERT_COLUMNS + " FROM inventory.ExpiryAlerts WHERE AlertId = ?",
                statement -> statement.setLong(1, id));
    }

    @Override
    public Optional<ExpiryAlert> findById(Long id, Long branchScope) {
        String sql = "SELECT " + ALERT_COLUMNS + " FROM inventory.ExpiryAlerts WHERE AlertId = ?" +
                (branchScope == null ? "" : " AND BranchId = ?");
        return queryOne(sql, statement -> {
            statement.setLong(1, id);
            if (branchScope != null) {
                statement.setLong(2, branchScope);
            }
        });
    }

    @Override
    public Optional<ExpiryAlert> findOpenByBranchAndLot(Long branchId, Long lotId) {
        return queryOne("SELECT " + ALERT_COLUMNS + " FROM inventory.ExpiryAlerts " +
                        "WHERE BranchId = ? AND LotId = ? AND Status = ?",
                statement -> {
                    statement.setLong(1, branchId);
                    statement.setLong(2, lotId);
                    statement.setString(3, ExpiryAlert.STATUS_OPEN);
                });
    }

    @Override
    public List<ExpiryAlert> findAll(Long branchId, String status, String severity) {
        StringBuilder sql = new StringBuilder(
                "SELECT " + ALERT_COLUMNS + " FROM inventory.ExpiryAlerts WHERE 1 = 1");
        List<Object> parameters = new ArrayList<>();
        if (branchId != null) {
            sql.append(" AND BranchId = ?");
            parameters.add(branchId);
        }
        if (status != null && !status.isBlank()) {
            sql.append(" AND Status = ?");
            parameters.add(status.trim().toUpperCase());
        }
        if (severity != null && !severity.isBlank()) {
            sql.append(" AND Severity = ?");
            parameters.add(severity.trim().toUpperCase());
        }
        sql.append(" ORDER BY DaysRemaining ASC, AlertId ASC");

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            bindValues(statement, parameters);
            try (ResultSet results = statement.executeQuery()) {
                List<ExpiryAlert> alerts = new ArrayList<>();
                while (results.next()) {
                    alerts.add(mapAlert(results));
                }
                return alerts;
            }
        } catch (SQLException e) {
            throw databaseFailure("tra cứu cảnh báo cận date", e);
        }
    }

    @Override
    public long nextSequenceForToday(String datePrefix) {
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT NEXT VALUE FOR inventory.ExpiryAlertSequence");
             ResultSet results = statement.executeQuery()) {
            if (!results.next()) {
                throw new SQLException("Không lấy được số thứ tự cảnh báo cận date");
            }
            return results.getLong(1);
        } catch (SQLException e) {
            throw databaseFailure("cấp mã cảnh báo cận date", e);
        }
    }

    @Override
    public List<DrugLotExpiryRecord> findLotRecords(Long branchId) {
        String sql = LOT_SELECT + "WHERE (? IS NULL OR l.BranchId = ?) AND COALESCE(s.QuantityBase, 0) > 0";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (branchId == null) {
                statement.setNull(1, Types.INTEGER);
                statement.setNull(2, Types.INTEGER);
            } else {
                statement.setLong(1, branchId);
                statement.setLong(2, branchId);
            }
            try (ResultSet results = statement.executeQuery()) {
                List<DrugLotExpiryRecord> records = new ArrayList<>();
                while (results.next()) {
                    records.add(mapLotRecord(results));
                }
                return records;
            }
        } catch (SQLException e) {
            throw databaseFailure("tra cứu lô thuốc và hạn dùng", e);
        }
    }

    @Override
    public Optional<DrugLotExpiryRecord> findLotRecord(Long branchId, Long lotId) {
        String sql = LOT_SELECT +
                "WHERE l.BranchId = ? AND l.LotId = ? AND COALESCE(s.QuantityBase, 0) > 0";
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, branchId);
            statement.setLong(2, lotId);
            try (ResultSet results = statement.executeQuery()) {
                return results.next() ? Optional.of(mapLotRecord(results)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw databaseFailure("tra cứu lô thuốc theo hạn dùng", e);
        }
    }

    @Override
    public void updateWarningDays(Long branchId, Long lotId, int newWarningDays, Long updatedBy) {
        String updateSql = "UPDATE inventory.ExpiryAlertSettings WITH (UPDLOCK, HOLDLOCK) " +
                "SET WarningDays = ?, UpdatedBy = ?, UpdatedAt = SYSDATETIME() WHERE BranchId = ? AND LotId = ?";
        String insertSql = "INSERT INTO inventory.ExpiryAlertSettings " +
                "(BranchId, LotId, WarningDays, UpdatedBy) VALUES (?, ?, ?, ?)";
        try (Connection connection = database.getConnection()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                int updated;
                try (PreparedStatement statement = connection.prepareStatement(updateSql)) {
                    statement.setInt(1, newWarningDays);
                    statement.setLong(2, updatedBy);
                    statement.setLong(3, branchId);
                    statement.setLong(4, lotId);
                    updated = statement.executeUpdate();
                }
                if (updated == 0) {
                    try (PreparedStatement statement = connection.prepareStatement(insertSql)) {
                        statement.setLong(1, branchId);
                        statement.setLong(2, lotId);
                        statement.setInt(3, newWarningDays);
                        statement.setLong(4, updatedBy);
                        statement.executeUpdate();
                    }
                }
                connection.commit();
                connection.setAutoCommit(previousAutoCommit);
            } catch (Exception e) {
                rollback(connection, previousAutoCommit, e);
                if (e instanceof SQLException) {
                    throw databaseFailure("cập nhật ngưỡng cảnh báo cận date", (SQLException) e);
                }
                if (e instanceof RuntimeException) {
                    throw (RuntimeException) e;
                }
                throw new IllegalStateException("Không thể cập nhật ngưỡng cảnh báo cận date", e);
            }
        } catch (SQLException e) {
            throw databaseFailure("cập nhật ngưỡng cảnh báo cận date", e);
        }
    }

    private Optional<ExpiryAlert> queryOne(String sql, StatementBinder binder) {
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            binder.bind(statement);
            try (ResultSet results = statement.executeQuery()) {
                return results.next() ? Optional.of(mapAlert(results)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw databaseFailure("tra cứu cảnh báo cận date", e);
        }
    }

    private void bindAlert(PreparedStatement statement, ExpiryAlert alert) throws SQLException {
        statement.setString(1, alert.getAlertCode());
        statement.setLong(2, alert.getBranchId());
        statement.setLong(3, alert.getDrugId());
        statement.setString(4, alert.getDrugName());
        statement.setLong(5, alert.getLotId());
        statement.setString(6, alert.getLotNumber());
        statement.setDate(7, java.sql.Date.valueOf(alert.getExpiryDate()));
        statement.setLong(8, alert.getDaysRemaining());
        statement.setBigDecimal(9, alert.getRemainingQuantity());
        statement.setString(10, alert.getSeverity());
        statement.setString(11, alert.getStatus());
        setNullableString(statement, 12, alert.getNote());
        setNullableLong(statement, 13, alert.getResolvedBy());
        setNullableTimestamp(statement, 14, alert.getDetectedAt());
        setNullableTimestamp(statement, 15, alert.getUpdatedAt());
        setNullableTimestamp(statement, 16, alert.getResolvedAt());
    }

    private ExpiryAlert mapAlert(ResultSet results) throws SQLException {
        ExpiryAlert alert = new ExpiryAlert();
        alert.setId(results.getLong("AlertId"));
        alert.setAlertCode(results.getString("AlertCode"));
        alert.setBranchId(results.getLong("BranchId"));
        alert.setDrugId(results.getLong("DrugId"));
        alert.setDrugName(results.getString("DrugName"));
        alert.setLotId(results.getLong("LotId"));
        alert.setLotNumber(results.getString("LotNumber"));
        alert.setExpiryDate(results.getDate("ExpiryDate").toLocalDate());
        alert.setDaysRemaining(results.getLong("DaysRemaining"));
        alert.setRemainingQuantity(results.getBigDecimal("RemainingQuantity"));
        alert.setSeverity(results.getString("Severity"));
        alert.setStatus(results.getString("Status"));
        alert.setNote(results.getString("Note"));
        alert.setResolvedBy(nullableLong(results, "ResolvedBy"));
        alert.setDetectedAt(nullableInstant(results, "DetectedAt"));
        alert.setUpdatedAt(nullableInstant(results, "UpdatedAt"));
        alert.setResolvedAt(nullableInstant(results, "ResolvedAt"));
        return alert;
    }

    private DrugLotExpiryRecord mapLotRecord(ResultSet results) throws SQLException {
        return new DrugLotExpiryRecord(
                results.getLong("BranchId"),
                results.getLong("DrugId"),
                results.getString("DrugName"),
                results.getLong("LotId"),
                results.getString("LotNumber"),
                results.getDate("ExpiryDate").toLocalDate(),
                results.getBigDecimal("RemainingQuantity"),
                results.getInt("WarningDays"));
    }

    private void bindValues(PreparedStatement statement, List<Object> values) throws SQLException {
        for (int i = 0; i < values.size(); i++) {
            Object value = values.get(i);
            if (value instanceof Long) {
                statement.setLong(i + 1, (Long) value);
            } else {
                statement.setString(i + 1, (String) value);
            }
        }
    }

    private void setNullableString(PreparedStatement statement, int index, String value) throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.NVARCHAR);
        } else {
            statement.setString(index, value);
        }
    }

    private void setNullableLong(PreparedStatement statement, int index, Long value) throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.BIGINT);
        } else {
            statement.setLong(index, value);
        }
    }

    private void setNullableTimestamp(PreparedStatement statement, int index, Instant value) throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.TIMESTAMP);
        } else {
            statement.setTimestamp(index, Timestamp.from(value));
        }
    }

    private Long nullableLong(ResultSet results, String column) throws SQLException {
        long value = results.getLong(column);
        return results.wasNull() ? null : value;
    }

    private Instant nullableInstant(ResultSet results, String column) throws SQLException {
        Timestamp value = results.getTimestamp(column);
        return value == null ? null : value.toInstant();
    }

    private void rollback(Connection connection, boolean previousAutoCommit, Exception original) {
        try {
            connection.rollback();
            connection.setAutoCommit(previousAutoCommit);
        } catch (SQLException rollbackException) {
            original.addSuppressed(rollbackException);
        }
    }

    private IllegalStateException databaseFailure(String operation, SQLException cause) {
        return new IllegalStateException("Lỗi cơ sở dữ liệu khi " + operation, cause);
    }

    @FunctionalInterface
    private interface StatementBinder {
        void bind(PreparedStatement statement) throws SQLException;
    }
}
