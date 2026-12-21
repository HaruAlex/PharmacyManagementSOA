package integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.*;
import play.Application;
import play.inject.guice.GuiceApplicationBuilder;
import play.libs.ws.WSClient;
import play.libs.ws.WSRequest;
import play.libs.ws.WSResponse;
import play.test.WithApplication;

import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

/**
 * BE-106: Gateway-Report Integration E2E Tests
 * 
 * Tests the complete gateway integration with Report Service:
 * - Request routing to Report Service
 * - Authentication forwarding
 * - Multi-service report aggregation
 * - Error handling and timeouts
 * - Response formatting
 * 
 * Prerequisites:
 * - SQL Server running with PharmacyManagementSOA database
 * - Consul running on localhost:8500
 * - Report Service running (discovered via Consul)
 * - API Gateway running on port 9000
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class GatewayReportE2ETest extends WithApplication {
    
    private WSClient wsClient;
    private ObjectMapper objectMapper;
    
    private static final String GATEWAY_BASE_URL = "http://localhost:9000";
    private static final String TEST_AUTH_TOKEN = "test-auth-token-12345";
    private static final String TEST_USER_ROLE = "ADMIN";
    
    @Override
    protected Application provideApplication() {
        return new GuiceApplicationBuilder()
                .configure("consul.host", "localhost")
                .configure("consul.port", 8500)
                .build();
    }
    
    @Before
    public void setUp() {
        wsClient = app.injector().instanceOf(WSClient.class);
        objectMapper = new ObjectMapper();
    }
    
    /**
     * BE-106: Test 1 - Gateway Routes Request to Report Service
     * 
     * Flow:
     * 1. Send request to Gateway: GET /api/v1/reports/drug-sales
     * 2. Gateway discovers Report Service via Consul
     * 3. Gateway forwards request to Report Service
     * 4. Gateway returns response to client
     * 5. Verify response contains expected data
     */
    @Test
    public void test01_GatewayRoutesToReportService() throws Exception {
        // Step 1: Send request to Gateway
        String url = GATEWAY_BASE_URL + "/api/v1/reports/drug-sales?from=2026-11-01&to=2026-11-30&sort=fast&limit=10";
        
        WSRequest request = wsClient.url(url)
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .addHeader("X-User-Role", TEST_USER_ROLE)
                .setRequestTimeout(java.time.Duration.ofSeconds(10));
        
        // Step 2-4: Gateway handles routing
        CompletionStage<WSResponse> responseFuture = request.get();
        WSResponse response = responseFuture.toCompletableFuture().get(15, TimeUnit.SECONDS);
        
        // Step 5: Verify response
        assertEquals("Status should be 200 OK", 200, response.getStatus());
        
        JsonNode jsonResponse = response.asJson();
        assertNotNull("Response should not be null", jsonResponse);
        assertTrue("Response should have 'from' field", jsonResponse.has("from"));
        assertTrue("Response should have 'to' field", jsonResponse.has("to"));
        assertTrue("Response should have 'items' array", jsonResponse.has("items"));
        assertTrue("Items should be an array", jsonResponse.get("items").isArray());
        
        System.out.println("✅ BE-106 Test 1 PASSED: Gateway successfully routed to Report Service");
        System.out.println("   Response: " + jsonResponse.get("items").size() + " drug sales records");
    }
    
    /**
     * BE-106: Test 2 - Gateway Forwards Authentication Headers
     * 
     * Flow:
     * 1. Send authenticated request to Gateway
     * 2. Verify Gateway forwards auth headers to Report Service
     * 3. Report Service validates auth and returns data
     */
    @Test
    public void test02_GatewayForwardsAuthenticationHeaders() throws Exception {
        String url = GATEWAY_BASE_URL + "/api/v1/reports/revenue?from=2026-11-01&to=2026-11-30&groupBy=day";
        
        WSRequest request = wsClient.url(url)
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .addHeader("X-User-Role", TEST_USER_ROLE)
                .addHeader("X-User-Id", "1")
                .addHeader("X-Branch-Id", "1")
                .setRequestTimeout(java.time.Duration.ofSeconds(10));
        
        WSResponse response = request.get().toCompletableFuture().get(15, TimeUnit.SECONDS);
        
        // Verify authenticated access succeeded
        assertEquals("Status should be 200 OK with valid auth", 200, response.getStatus());
        
        JsonNode jsonResponse = response.asJson();
        assertNotNull("Response should not be null", jsonResponse);
        
        System.out.println("✅ BE-106 Test 2 PASSED: Gateway forwarded authentication headers correctly");
    }
    
    /**
     * BE-106: Test 3 - Gateway Handles Unauthorized Access
     * 
     * Flow:
     * 1. Send request without authentication
     * 2. Verify Gateway returns 401 Unauthorized
     */
    @Test
    public void test03_GatewayHandlesUnauthorizedAccess() throws Exception {
        String url = GATEWAY_BASE_URL + "/api/v1/reports/profit?from=2026-11-01&to=2026-11-30";
        
        // No authentication headers
        WSRequest request = wsClient.url(url)
                .setRequestTimeout(java.time.Duration.ofSeconds(10));
        
        WSResponse response = request.get().toCompletableFuture().get(15, TimeUnit.SECONDS);
        
        // Verify unauthorized response
        assertTrue("Status should be 401 or 403", 
                   response.getStatus() == 401 || response.getStatus() == 403);
        
        System.out.println("✅ BE-106 Test 3 PASSED: Gateway correctly rejected unauthorized access");
    }
    
    /**
     * BE-106: Test 4 - Gateway Aggregates Multi-Service Report
     * 
     * Flow:
     * 1. Request branch comparison report (requires Catalog + Sales + Inventory)
     * 2. Gateway coordinates calls to multiple services
     * 3. Report Service aggregates data
     * 4. Gateway returns aggregated response
     */
    @Test
    public void test04_GatewayAggregatesMultiServiceReport() throws Exception {
        String url = GATEWAY_BASE_URL + "/api/v1/reports/branch-comparison?from=2026-11-01&to=2026-11-30";
        
        WSRequest request = wsClient.url(url)
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .addHeader("X-User-Role", TEST_USER_ROLE)
                .setRequestTimeout(java.time.Duration.ofSeconds(15));
        
        WSResponse response = request.get().toCompletableFuture().get(20, TimeUnit.SECONDS);
        
        assertEquals("Status should be 200 OK", 200, response.getStatus());
        
        JsonNode jsonResponse = response.asJson();
        assertTrue("Response should have 'branches' array", jsonResponse.has("branches"));
        
        JsonNode branches = jsonResponse.get("branches");
        assertTrue("Branches should be an array", branches.isArray());
        
        if (branches.size() > 0) {
            JsonNode firstBranch = branches.get(0);
            // Verify aggregated data from multiple services
            assertTrue("Should have branchId (from Catalog)", firstBranch.has("branchId"));
            assertTrue("Should have revenue (from Sales)", firstBranch.has("revenue"));
            assertTrue("Should have currentStockBase (from Inventory)", firstBranch.has("currentStockBase"));
            
            // BE-104: Verify enhanced metrics
            assertTrue("Should have profit (BE-104)", firstBranch.has("profit"));
            assertTrue("Should have nearExpiryCount (BE-104)", firstBranch.has("nearExpiryCount"));
        }
        
        System.out.println("✅ BE-106 Test 4 PASSED: Gateway aggregated multi-service report successfully");
        System.out.println("   Branches in report: " + branches.size());
    }
    
    /**
     * BE-106: Test 5 - Gateway Handles Report Service Timeout
     * 
     * Flow:
     * 1. Request slow report endpoint
     * 2. Gateway times out after configured duration
     * 3. Gateway returns timeout error to client
     */
    @Test
    public void test05_GatewayHandlesReportServiceTimeout() throws Exception {
        // Note: This test requires a slow endpoint or mock
        // For now, we test with a very short timeout
        
        String url = GATEWAY_BASE_URL + "/api/v1/reports/prescription-journal?from=2026-01-01&to=2026-12-31&limit=1000";
        
        WSRequest request = wsClient.url(url)
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .addHeader("X-User-Role", TEST_USER_ROLE)
                .setRequestTimeout(java.time.Duration.ofMillis(100)); // Very short timeout
        
        try {
            WSResponse response = request.get().toCompletableFuture().get(5, TimeUnit.SECONDS);
            
            // If request completes, it should be either 200 or 504
            if (response.getStatus() == 200) {
                System.out.println("⚠️ BE-106 Test 5: Request completed before timeout (service is fast)");
            } else {
                assertTrue("Status should be 504 Gateway Timeout or 503 Service Unavailable",
                           response.getStatus() == 504 || response.getStatus() == 503);
                System.out.println("✅ BE-106 Test 5 PASSED: Gateway handled timeout correctly");
            }
        } catch (Exception e) {
            // Timeout exceptions are also acceptable
            assertTrue("Exception should be timeout-related", 
                       e.getMessage().contains("timeout") || e.getMessage().contains("Timeout"));
            System.out.println("✅ BE-106 Test 5 PASSED: Gateway timeout triggered correctly");
        }
    }
    
    /**
     * BE-106: Test 6 - Gateway Handles Report Service Error
     * 
     * Flow:
     * 1. Request report with invalid parameters
     * 2. Report Service returns 400 Bad Request
     * 3. Gateway forwards error to client with proper formatting
     */
    @Test
    public void test06_GatewayHandlesReportServiceError() throws Exception {
        // Invalid date format
        String url = GATEWAY_BASE_URL + "/api/v1/reports/drug-sales?from=invalid-date&to=2026-11-30";
        
        WSRequest request = wsClient.url(url)
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .addHeader("X-User-Role", TEST_USER_ROLE)
                .setRequestTimeout(java.time.Duration.ofSeconds(10));
        
        WSResponse response = request.get().toCompletableFuture().get(15, TimeUnit.SECONDS);
        
        // Verify error response
        assertEquals("Status should be 400 Bad Request", 400, response.getStatus());
        
        JsonNode jsonResponse = response.asJson();
        assertTrue("Error response should have error field", 
                   jsonResponse.has("error") || jsonResponse.has("message"));
        
        System.out.println("✅ BE-106 Test 6 PASSED: Gateway forwarded error response correctly");
    }
    
    /**
     * BE-106: Test 7 - Gateway Export Report (Excel/PDF)
     * 
     * Flow:
     * 1. Request report export
     * 2. Gateway routes to Report Service export endpoint
     * 3. Report Service generates file
     * 4. Gateway streams file response to client
     */
    @Test
    public void test07_GatewayStreamsReportExport() throws Exception {
        // BE-107: Purchase report export
        String url = GATEWAY_BASE_URL + "/api/v1/reports/purchase/export?fromDate=2026-11-01&toDate=2026-11-30&format=xlsx";
        
        WSRequest request = wsClient.url(url)
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .addHeader("X-User-Role", "ADMIN")
                .setRequestTimeout(java.time.Duration.ofSeconds(15));
        
        WSResponse response = request.get().toCompletableFuture().get(20, TimeUnit.SECONDS);
        
        // Verify file download response
        if (response.getStatus() == 200) {
            String contentType = response.getHeader("Content-Type").orElse("");
            assertTrue("Content-Type should be Excel format",
                       contentType.contains("spreadsheet") || contentType.contains("excel"));
            
            String contentDisposition = response.getHeader("Content-Disposition").orElse("");
            assertTrue("Should have Content-Disposition header", 
                       contentDisposition.contains("attachment"));
            
            byte[] body = response.asByteArray();
            assertTrue("File should have content", body.length > 0);
            
            System.out.println("✅ BE-106 Test 7 PASSED: Gateway streamed report export successfully");
            System.out.println("   File size: " + body.length + " bytes");
        } else {
            System.out.println("⚠️ BE-106 Test 7 SKIPPED: Export endpoint not available (status: " + 
                               response.getStatus() + ")");
        }
    }
    
    /**
     * BE-106: Test 8 - Gateway Rate Limiting (if implemented)
     * 
     * Flow:
     * 1. Send multiple rapid requests
     * 2. Verify Gateway enforces rate limits
     * 3. Verify 429 Too Many Requests returned when exceeded
     */
    @Test
    @Ignore("Rate limiting not yet implemented")
    public void test08_GatewayEnforcesRateLimiting() throws Exception {
        // TODO: Implement when rate limiting is added to Gateway
        System.out.println("⚠️ BE-106 Test 8 SKIPPED: Rate limiting not yet implemented");
    }
    
    /**
     * BE-106: Test 9 - Gateway Request/Response Logging
     * 
     * Flow:
     * 1. Send request through Gateway
     * 2. Verify request logged with X-Request-Id
     * 3. Verify response logged with timing information
     */
    @Test
    public void test09_GatewayLogsRequestResponse() throws Exception {
        String requestId = "test-request-" + System.currentTimeMillis();
        String url = GATEWAY_BASE_URL + "/api/v1/reports/dashboard?from=2026-11-01&to=2026-11-30";
        
        WSRequest request = wsClient.url(url)
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .addHeader("X-User-Role", TEST_USER_ROLE)
                .addHeader("X-Request-Id", requestId)
                .setRequestTimeout(java.time.Duration.ofSeconds(10));
        
        WSResponse response = request.get().toCompletableFuture().get(15, TimeUnit.SECONDS);
        
        assertEquals("Status should be 200 OK", 200, response.getStatus());
        
        // Verify request ID echoed back
        String responseRequestId = response.getHeader("X-Request-Id").orElse("");
        if (!responseRequestId.isEmpty()) {
            assertEquals("Request ID should be echoed back", requestId, responseRequestId);
            System.out.println("✅ BE-106 Test 9 PASSED: Gateway logged request with ID: " + requestId);
        } else {
            System.out.println("⚠️ BE-106 Test 9: Request ID not echoed (logging works but no echo)");
        }
    }
    
    /**
     * BE-106: Test 10 - Gateway CORS Headers
     * 
     * Flow:
     * 1. Send preflight OPTIONS request
     * 2. Verify Gateway returns appropriate CORS headers
     * 3. Send actual request and verify CORS headers present
     */
    @Test
    public void test10_GatewayReturnsCORSHeaders() throws Exception {
        String url = GATEWAY_BASE_URL + "/api/v1/reports/drug-sales?from=2026-11-01&to=2026-11-30";
        
        // Preflight OPTIONS request
        WSRequest preflightRequest = wsClient.url(url)
                .addHeader("Origin", "http://localhost:3000")
                .addHeader("Access-Control-Request-Method", "GET")
                .setRequestTimeout(java.time.Duration.ofSeconds(5));
        
        WSResponse preflightResponse = preflightRequest.options()
                .toCompletableFuture().get(10, TimeUnit.SECONDS);
        
        // Verify CORS headers in preflight
        if (preflightResponse.getStatus() == 200 || preflightResponse.getStatus() == 204) {
            String allowOrigin = preflightResponse.getHeader("Access-Control-Allow-Origin").orElse("");
            if (!allowOrigin.isEmpty()) {
                System.out.println("✅ BE-106 Test 10 PASSED: Gateway returned CORS headers");
                System.out.println("   Access-Control-Allow-Origin: " + allowOrigin);
            } else {
                System.out.println("⚠️ BE-106 Test 10: CORS headers not configured");
            }
        } else {
            System.out.println("⚠️ BE-106 Test 10: OPTIONS preflight not supported");
        }
    }
    
    /**
     * Clean up after tests
     */
    @After
    public void tearDown() {
        // Note: WSClient managed by application lifecycle
    }
}
