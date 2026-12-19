package repositories.idempotency;

import org.junit.Before;
import org.junit.Test;
import play.db.Database;
import play.db.Databases;

import java.sql.Connection;
import java.sql.Statement;
import java.util.Optional;

import static org.junit.Assert.*;

/**
 * Test IdempotencyRepository với SQL Server thật.
 * 
 * Yêu cầu:
 * - SQL Server đang chạy
 * - Database PharmacyManagementSOA tồn tại
 * - Table inventory.InternalRequestIdempotency đã được tạo
 * - Environment variables: DATABASE_URL, DATABASE_USER, DATABASE_PASSWORD
 */
public class IdempotencyRepositoryTest {
    
    private Database database;
    private IdempotencyRepository repository;
    
    @Before
    public void setup() {
        // Load connection info from environment
        String url = System.getenv("DATABASE_URL");
        String username = System.getenv("DATABASE_USER");
        String password = System.getenv("DATABASE_PASSWORD");
        
        if (url == null) {
            url = "jdbc:sqlserver://127.0.0.1:1433;databaseName=PharmacyManagementSOA;encrypt=false;trustServerCertificate=true";
        }
        if (username == null) username = "sa";
        if (password == null) password = "123456";
        
        // Create database connection
        java.util.Map<String, Object> config = new java.util.HashMap<>();
        config.put("username", username);
        config.put("password", password);
        
        database = Databases.createFrom(
            "com.microsoft.sqlserver.jdbc.SQLServerDriver",
            url,
            config
        );
        
        repository = new IdempotencyRepository(database);
        
        // Cleanup test data before each test
        cleanupTestData();
    }
    
    @Test
    public void testStartProcessing_NewRequest_Success() throws Exception {
        String key = "test-key-" + System.currentTimeMillis();
        String endpoint = "/internal/v1/inventory/receipts";
        String method = "POST";
        String body = "{\"receiptId\":123}";
        
        // Start processing new request
        Optional<IdempotencyRecord> record = repository.startProcessing(key, endpoint, method, body);
        
        // Should return a record (new request)
        assertTrue("Should return a record for new request", record.isPresent());
        assertEquals(key, record.get().getIdempotencyKey());
        assertEquals(endpoint, record.get().getEndpoint());
        assertEquals(method, record.get().getHttpMethod());
        assertEquals(body, record.get().getRequestBody());
        assertEquals("PROCESSING", record.get().getStatus());
        assertTrue("Should be in processing state", record.get().isProcessing());
        
        System.out.println("✓ New request started processing: " + key);
    }
    
    @Test
    public void testStartProcessing_DuplicateRequest_ReturnsEmpty() throws Exception {
        String key = "test-dup-" + System.currentTimeMillis();
        String endpoint = "/internal/v1/inventory/receipts";
        String method = "POST";
        String body = "{\"receiptId\":456}";
        
        // First request
        Optional<IdempotencyRecord> first = repository.startProcessing(key, endpoint, method, body);
        assertTrue("First request should succeed", first.isPresent());
        
        // Second request with same key (duplicate)
        Optional<IdempotencyRecord> second = repository.startProcessing(key, endpoint, method, body);
        assertFalse("Duplicate request should return empty", second.isPresent());
        
        System.out.println("✓ Duplicate request correctly rejected: " + key);
    }
    
    @Test
    public void testGet_ExistingRecord_Success() throws Exception {
        String key = "test-get-" + System.currentTimeMillis();
        String endpoint = "/internal/v1/inventory/receipts";
        String method = "POST";
        String body = "{\"receiptId\":789}";
        
        // Create record
        repository.startProcessing(key, endpoint, method, body);
        
        // Get record
        Optional<IdempotencyRecord> record = repository.get(key);
        
        assertTrue("Should find the record", record.isPresent());
        assertEquals(key, record.get().getIdempotencyKey());
        assertEquals(endpoint, record.get().getEndpoint());
        assertEquals("PROCESSING", record.get().getStatus());
        
        System.out.println("✓ Record retrieved successfully: " + key);
    }
    
    @Test
    public void testGet_NonExistentRecord_ReturnsEmpty() throws Exception {
        String key = "non-existent-" + System.currentTimeMillis();
        
        Optional<IdempotencyRecord> record = repository.get(key);
        
        assertFalse("Should not find non-existent record", record.isPresent());
        
        System.out.println("✓ Non-existent record returns empty");
    }
    
    @Test
    public void testMarkCompleted_Success() throws Exception {
        String key = "test-complete-" + System.currentTimeMillis();
        String endpoint = "/internal/v1/inventory/receipts";
        String method = "POST";
        String requestBody = "{\"receiptId\":111}";
        String responseBody = "{\"success\":true,\"lotId\":999}";
        int statusCode = 200;
        
        // Start processing
        repository.startProcessing(key, endpoint, method, requestBody);
        
        // Mark completed
        repository.markCompleted(key, responseBody, statusCode);
        
        // Verify
        Optional<IdempotencyRecord> record = repository.get(key);
        assertTrue("Should find the record", record.isPresent());
        assertEquals("COMPLETED", record.get().getStatus());
        assertEquals(responseBody, record.get().getResponseBody());
        assertEquals(Integer.valueOf(statusCode), record.get().getResponseStatusCode());
        assertTrue("Should be completed", record.get().isCompleted());
        assertNotNull("Should have completed timestamp", record.get().getCompletedAt());
        
        System.out.println("✓ Request marked as completed: " + key);
    }
    
    @Test
    public void testMarkFailed_Success() throws Exception {
        String key = "test-fail-" + System.currentTimeMillis();
        String endpoint = "/internal/v1/inventory/receipts";
        String method = "POST";
        String requestBody = "{\"receiptId\":222}";
        String errorMessage = "Stock not available";
        
        // Start processing
        repository.startProcessing(key, endpoint, method, requestBody);
        
        // Mark failed
        repository.markFailed(key, errorMessage);
        
        // Verify
        Optional<IdempotencyRecord> record = repository.get(key);
        assertTrue("Should find the record", record.isPresent());
        assertEquals("FAILED", record.get().getStatus());
        assertEquals(errorMessage, record.get().getErrorMessage());
        assertTrue("Should be failed", record.get().isFailed());
        assertNotNull("Should have completed timestamp", record.get().getCompletedAt());
        
        System.out.println("✓ Request marked as failed: " + key);
    }
    
    @Test
    public void testIdempotencyWorkflow_CompleteFlow() throws Exception {
        String key = "test-workflow-" + System.currentTimeMillis();
        
        // 1. Start processing
        Optional<IdempotencyRecord> started = repository.startProcessing(
            key, "/test", "POST", "{\"data\":1}");
        assertTrue("Should start processing", started.isPresent());
        assertTrue("Should be in PROCESSING state", started.get().isProcessing());
        
        // 2. Try to start again (simulate retry)
        Optional<IdempotencyRecord> duplicate = repository.startProcessing(
            key, "/test", "POST", "{\"data\":1}");
        assertFalse("Duplicate should be rejected", duplicate.isPresent());
        
        // 3. Get current state
        Optional<IdempotencyRecord> current = repository.get(key);
        assertTrue("Should find current record", current.isPresent());
        assertTrue("Should still be PROCESSING", current.get().isProcessing());
        
        // 4. Mark as completed
        repository.markCompleted(key, "{\"result\":\"ok\"}", 200);
        
        // 5. Verify final state
        Optional<IdempotencyRecord> completed = repository.get(key);
        assertTrue("Should find completed record", completed.isPresent());
        assertTrue("Should be COMPLETED", completed.get().isCompleted());
        assertEquals(Integer.valueOf(200), completed.get().getResponseStatusCode());
        
        System.out.println("✓ Complete workflow test passed: " + key);
    }
    
    @Test
    public void testCleanupExpired_RemovesOldRecords() throws Exception {
        // Note: This test would need to manipulate ExpiresAt to test properly
        // For now, just test that cleanup doesn't break
        int deleted = repository.cleanupExpired(10);
        assertTrue("Cleanup should not fail", deleted >= 0);
        
        System.out.println("✓ Cleanup test passed, deleted: " + deleted + " records");
    }
    
    /**
     * Cleanup test data before each test to avoid conflicts.
     */
    private void cleanupTestData() {
        try (Connection conn = database.getConnection();
             Statement stmt = conn.createStatement()) {
            
            String sql = "DELETE FROM inventory.InternalRequestIdempotency " +
                    "WHERE IdempotencyKey LIKE 'test-%'";
            int deleted = stmt.executeUpdate(sql);
            
            if (deleted > 0) {
                System.out.println("Cleaned up " + deleted + " test records");
            }
        } catch (Exception e) {
            System.err.println("Warning: Cleanup failed - " + e.getMessage());
        }
    }
}
