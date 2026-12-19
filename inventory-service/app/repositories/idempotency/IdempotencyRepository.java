package repositories.idempotency;

import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.sql.*;
import java.time.Instant;
import java.util.Optional;

/**
 * Repository để quản lý idempotency cho Internal API requests.
 * 
 * Đảm bảo rằng các request trùng lặp (do retry, network issues, etc.)
 * không tạo ra duplicate data hoặc side effects.
 * 
 * Thread-safe: Dựa vào database constraints (PRIMARY KEY) để đảm bảo
 * chỉ có một request với cùng idempotencyKey được xử lý.
 */
@Singleton
public class IdempotencyRepository {
    
    private final Database database;
    
    @Inject
    public IdempotencyRepository(Database database) {
        this.database = database;
    }
    
    /**
     * Bắt đầu xử lý một request mới.
     * 
     * @return IdempotencyRecord nếu đây là request mới (chưa tồn tại)
     * @return Optional.empty() nếu request đã tồn tại (duplicate)
     * @throws SQLException nếu có lỗi database
     */
    public Optional<IdempotencyRecord> startProcessing(
            String idempotencyKey,
            String endpoint,
            String httpMethod,
            String requestBody) throws SQLException {
        
        try (Connection conn = database.getConnection()) {
            // Try to insert new record
            String sql = "INSERT INTO inventory.InternalRequestIdempotency " +
                    "(IdempotencyKey, Endpoint, HttpMethod, RequestBody, Status, CreatedAt, ExpiresAt) " +
                    "VALUES (?, ?, ?, ?, 'PROCESSING', SYSDATETIME(), DATEADD(HOUR, 24, SYSDATETIME()))";
            
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, idempotencyKey);
                ps.setString(2, endpoint);
                ps.setString(3, httpMethod);
                ps.setString(4, requestBody);
                
                int inserted = ps.executeUpdate();
                
                if (inserted == 1) {
                    // Successfully inserted - this is a new request
                    return Optional.of(new IdempotencyRecord(
                        idempotencyKey,
                        endpoint,
                        httpMethod,
                        requestBody,
                        null,
                        null,
                        "PROCESSING",
                        null,
                        Instant.now(),
                        null,
                        1
                    ));
                }
            } catch (SQLException e) {
                // Check if it's a duplicate key error (violation of PRIMARY KEY)
                if (e.getSQLState().startsWith("23")) { // Integrity constraint violation
                    // Record already exists - this is a duplicate request
                    return Optional.empty();
                }
                // Other SQL errors should be thrown
                throw e;
            }
        }
        
        return Optional.empty();
    }
    
    /**
     * Lấy thông tin về một idempotency record.
     * 
     * @return IdempotencyRecord nếu tồn tại
     * @throws SQLException nếu có lỗi database
     */
    public Optional<IdempotencyRecord> get(String idempotencyKey) throws SQLException {
        String sql = "SELECT IdempotencyKey, Endpoint, HttpMethod, RequestBody, " +
                "ResponseBody, ResponseStatusCode, Status, ErrorMessage, " +
                "CreatedAt, CompletedAt, Version " +
                "FROM inventory.InternalRequestIdempotency " +
                "WHERE IdempotencyKey = ?";
        
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setString(1, idempotencyKey);
            
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRecord(rs));
                }
            }
        }
        
        return Optional.empty();
    }
    
    /**
     * Đánh dấu request đã hoàn thành thành công.
     * 
     * @param idempotencyKey Key của request
     * @param responseBody Response body (JSON)
     * @param statusCode HTTP status code
     * @throws SQLException nếu có lỗi database
     */
    public void markCompleted(
            String idempotencyKey,
            String responseBody,
            int statusCode) throws SQLException {
        
        String sql = "UPDATE inventory.InternalRequestIdempotency " +
                "SET Status = 'COMPLETED', " +
                "ResponseBody = ?, " +
                "ResponseStatusCode = ?, " +
                "CompletedAt = SYSDATETIME(), " +
                "Version = Version + 1 " +
                "WHERE IdempotencyKey = ? AND Status = 'PROCESSING'";
        
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setString(1, responseBody);
            ps.setInt(2, statusCode);
            ps.setString(3, idempotencyKey);
            
            int updated = ps.executeUpdate();
            
            if (updated == 0) {
                throw new SQLException(
                    "Cannot mark completed: record not found or not in PROCESSING state");
            }
        }
    }
    
    /**
     * Đánh dấu request đã thất bại.
     * 
     * @param idempotencyKey Key của request
     * @param errorMessage Error message
     * @throws SQLException nếu có lỗi database
     */
    public void markFailed(
            String idempotencyKey,
            String errorMessage) throws SQLException {
        
        String sql = "UPDATE inventory.InternalRequestIdempotency " +
                "SET Status = 'FAILED', " +
                "ErrorMessage = ?, " +
                "CompletedAt = SYSDATETIME(), " +
                "Version = Version + 1 " +
                "WHERE IdempotencyKey = ? AND Status = 'PROCESSING'";
        
        try (Connection conn = database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            
            ps.setString(1, errorMessage);
            ps.setString(2, idempotencyKey);
            
            int updated = ps.executeUpdate();
            
            if (updated == 0) {
                throw new SQLException(
                    "Cannot mark failed: record not found or not in PROCESSING state");
            }
        }
    }
    
    /**
     * Cleanup expired records.
     * Nên được gọi định kỳ bởi background job.
     * 
     * @param batchSize Số lượng records xóa mỗi batch
     * @return Tổng số records đã xóa
     * @throws SQLException nếu có lỗi database
     */
    public int cleanupExpired(int batchSize) throws SQLException {
        String sql = "DELETE TOP (?) FROM inventory.InternalRequestIdempotency " +
                "WHERE ExpiresAt < SYSDATETIME() AND Status = 'COMPLETED'";
        
        int totalDeleted = 0;
        
        try (Connection conn = database.getConnection()) {
            int deletedRows = batchSize;
            
            while (deletedRows == batchSize) {
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setInt(1, batchSize);
                    deletedRows = ps.executeUpdate();
                    totalDeleted += deletedRows;
                }
                
                // Small delay to avoid blocking
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        
        return totalDeleted;
    }
    
    /**
     * Map ResultSet to IdempotencyRecord.
     */
    private IdempotencyRecord mapRecord(ResultSet rs) throws SQLException {
        return new IdempotencyRecord(
            rs.getString("IdempotencyKey"),
            rs.getString("Endpoint"),
            rs.getString("HttpMethod"),
            rs.getString("RequestBody"),
            rs.getString("ResponseBody"),
            rs.getObject("ResponseStatusCode", Integer.class),
            rs.getString("Status"),
            rs.getString("ErrorMessage"),
            rs.getTimestamp("CreatedAt").toInstant(),
            rs.getTimestamp("CompletedAt") != null ? 
                rs.getTimestamp("CompletedAt").toInstant() : null,
            rs.getInt("Version")
        );
    }
}
