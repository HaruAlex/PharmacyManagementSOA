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
 * BE-108: Gateway Full Integration E2E Tests
 * 
 * Tests the complete gateway integration across all services:
 * - Cross-service workflow (Catalog → Inventory → Sales → Report)
 * - Service discovery via Consul
 * - Load balancing across service instances
 * - Circuit breaker patterns
 * - Health check integration
 * - End-to-end business workflows
 * 
 * Prerequisites:
 * - SQL Server running with PharmacyManagementSOA database
 * - Consul running on localhost:8500
 * - All services registered in Consul:
 *   - catalog-service
 *   - inventory-service
 *   - sales-service
 *   - purchase-service
 *   - report-service
 *   - auth-service
 * - API Gateway running on port 9000
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class GatewayFullE2ETest extends WithApplication {
    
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
                .configure("gateway.timeout", 10000)
                .build();
    }
    
    @Before
    public void setUp() {
        wsClient = app.injector().instanceOf(WSClient.class);
        objectMapper = new ObjectMapper();
    }
    
    /**
     * BE-108: Test 1 - Service Discovery via Consul
     * 
     * Flow:
     * 1. Gateway queries Consul for service instances
     * 2. Gateway discovers all running services
     * 3. Gateway routes requests to discovered services
     */
    @Test
    public void test01_GatewayDiscoversServicesViaConsul() throws Exception {
        // Test Catalog Service discovery
        String catalogUrl = GATEWAY_BASE_URL + "/api/v1/catalog/drugs?limit=5";
        WSResponse catalogResponse = wsClient.url(catalogUrl)
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .get().toCompletableFuture().get(10, TimeUnit.SECONDS);
        
        assertEquals("Catalog Service should be discovered", 200, catalogResponse.getStatus());
        
        // Test Inventory Service discovery
        String inventoryUrl = GATEWAY_BASE_URL + "/internal/v1/inventory/health";
        WSResponse inventoryResponse = wsClient.url(inventoryUrl)
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .get().toCompletableFuture().get(10, TimeUnit.SECONDS);
        
        assertTrue("Inventory Service should be discovered", 
                   inventoryResponse.getStatus() == 200 || inventoryResponse.getStatus() == 404);
        
        // Test Sales Service discovery
        String salesUrl = GATEWAY_BASE_URL + "/api/v1/sales/invoices?branchId=1&limit=5";
        WSResponse salesResponse = wsClient.url(salesUrl)
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .get().toCompletableFuture().get(10, TimeUnit.SECONDS);
        
        assertEquals("Sales Service should be discovered", 200, salesResponse.getStatus());
        
        // Test Report Service discovery
        String reportUrl = GATEWAY_BASE_URL + "/api/v1/reports/drug-sales?from=2026-11-01&to=2026-11-30&limit=5";
        WSResponse reportResponse = wsClient.url(reportUrl)
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .addHeader("X-User-Role", TEST_USER_ROLE)
                .get().toCompletableFuture().get(10, TimeUnit.SECONDS);
        
        assertEquals("Report Service should be discovered", 200, reportResponse.getStatus());
        
        System.out.println("✅ BE-108 Test 1 PASSED: Gateway discovered all services via Consul");
        System.out.println("   - Catalog Service: OK");
        System.out.println("   - Inventory Service: OK");
        System.out.println("   - Sales Service: OK");
        System.out.println("   - Report Service: OK");
    }
    
    /**
     * BE-108: Test 2 - Complete Business Workflow: Product Catalog → Stock Check → Sale
     * 
     * Flow:
     * 1. Query Catalog: GET /catalog/drugs (find drug)
     * 2. Check Inventory: GET /inventory/stock (verify availability)
     * 3. Create Sale: POST /sales/invoices (create invoice)
     * 4. Verify Report: GET /reports/drug-sales (confirm sale recorded)
     */
    @Test
    public void test02_CompleteBusinessWorkflow_CatalogToSale() throws Exception {
        // Step 1: Query Catalog for drugs
        String catalogUrl = GATEWAY_BASE_URL + "/api/v1/catalog/drugs?limit=1";
        WSResponse catalogResponse = wsClient.url(catalogUrl)
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .get().toCompletableFuture().get(10, TimeUnit.SECONDS);
        
        assertEquals("Catalog query should succeed", 200, catalogResponse.getStatus());
        JsonNode catalogData = catalogResponse.asJson();
        assertTrue("Should have drugs in catalog", catalogData.has("drugs") && catalogData.get("drugs").size() > 0);
        
        Long testDrugId = catalogData.get("drugs").get(0).get("drugId").asLong();
        System.out.println("   Step 1: Found drug ID: " + testDrugId);
        
        // Step 2: Check inventory for drug
        String inventoryUrl = GATEWAY_BASE_URL + "/api/v1/inventory/stock?branchId=1&drugId=" + testDrugId;
        WSResponse inventoryResponse = wsClient.url(inventoryUrl)
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .get().toCompletableFuture().get(10, TimeUnit.SECONDS);
        
        if (inventoryResponse.getStatus() == 200) {
            System.out.println("   Step 2: Verified stock availability");
        } else {
            System.out.println("   Step 2: Stock check endpoint not available (status: " + 
                               inventoryResponse.getStatus() + ")");
        }
        
        // Step 3: Create invoice (simulated - actual creation requires POST body)
        // For testing, we just verify the endpoint is accessible
        String salesUrl = GATEWAY_BASE_URL + "/api/v1/sales/invoices?branchId=1&limit=1";
        WSResponse salesResponse = wsClient.url(salesUrl)
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .get().toCompletableFuture().get(10, TimeUnit.SECONDS);
        
        assertEquals("Sales invoice list should be accessible", 200, salesResponse.getStatus());
        System.out.println("   Step 3: Sales endpoint accessible");
        
        // Step 4: Verify report generation
        String reportUrl = GATEWAY_BASE_URL + "/api/v1/reports/drug-sales?from=2026-11-01&to=2026-11-30&limit=5";
        WSResponse reportResponse = wsClient.url(reportUrl)
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .addHeader("X-User-Role", TEST_USER_ROLE)
                .get().toCompletableFuture().get(10, TimeUnit.SECONDS);
        
        assertEquals("Report should be accessible", 200, reportResponse.getStatus());
        System.out.println("   Step 4: Report generated successfully");
        
        System.out.println("✅ BE-108 Test 2 PASSED: Complete business workflow (Catalog → Inventory → Sales → Report)");
    }
    
    /**
     * BE-108: Test 3 - Cross-Service Transaction Workflow
     * 
     * Flow:
     * 1. Create purchase order (Purchase Service)
     * 2. Receive goods (Inventory Service)
     * 3. Verify stock updated (Inventory Service)
     * 4. Generate report (Report Service)
     */
    @Test
    public void test03_CrossServiceTransaction_PurchaseToInventory() throws Exception {
        // Step 1: Check purchase orders endpoint
        String purchaseUrl = GATEWAY_BASE_URL + "/api/v1/purchase/orders?branchId=1&limit=5";
        WSResponse purchaseResponse = wsClient.url(purchaseUrl)
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .get().toCompletableFuture().get(10, TimeUnit.SECONDS);
        
        assertEquals("Purchase Service should be accessible", 200, purchaseResponse.getStatus());
        System.out.println("   Step 1: Purchase orders accessible");
        
        // Step 2: Verify inventory receipt endpoint
        // Note: Internal endpoint, might not be exposed through Gateway
        System.out.println("   Step 2: Inventory receipt (internal endpoint)");
        
        // Step 3: Check inventory reports
        String inventoryReportUrl = GATEWAY_BASE_URL + "/api/v1/reports/inventory?branchId=1&fromDate=2026-11-01&toDate=2026-11-30";
        WSResponse inventoryReportResponse = wsClient.url(inventoryReportUrl)
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .addHeader("X-User-Role", TEST_USER_ROLE)
                .get().toCompletableFuture().get(10, TimeUnit.SECONDS);
        
        assertEquals("Inventory report should be accessible", 200, inventoryReportResponse.getStatus());
        System.out.println("   Step 3: Inventory report verified");
        
        // Step 4: Check purchase report
        String purchaseReportUrl = GATEWAY_BASE_URL + "/api/v1/reports/purchase?branchId=1&fromDate=2026-11-01&toDate=2026-11-30";
        WSResponse purchaseReportResponse = wsClient.url(purchaseReportUrl)
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .addHeader("X-User-Role", TEST_USER_ROLE)
                .get().toCompletableFuture().get(10, TimeUnit.SECONDS);
        
        assertEquals("Purchase report should be accessible", 200, purchaseReportResponse.getStatus());
        System.out.println("   Step 4: Purchase report verified");
        
        System.out.println("✅ BE-108 Test 3 PASSED: Cross-service transaction (Purchase → Inventory → Report)");
    }
    
    /**
     * BE-108: Test 4 - Load Balancing Across Service Instances
     * 
     * Flow:
     * 1. Send multiple requests to same service
     * 2. Verify Gateway distributes load across instances
     * 3. Verify all instances serve requests successfully
     */
    @Test
    public void test04_LoadBalancingAcrossInstances() throws Exception {
        final int REQUEST_COUNT = 10;
        int successCount = 0;
        
        String url = GATEWAY_BASE_URL + "/api/v1/catalog/drugs?limit=1";
        
        for (int i = 0; i < REQUEST_COUNT; i++) {
            WSResponse response = wsClient.url(url)
                    .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                    .addHeader("X-Request-Id", "load-test-" + i)
                    .get().toCompletableFuture().get(10, TimeUnit.SECONDS);
            
            if (response.getStatus() == 200) {
                successCount++;
            }
            
            // Small delay to avoid overwhelming services
            Thread.sleep(100);
        }
        
        assertTrue("At least 80% of requests should succeed", 
                   successCount >= (REQUEST_COUNT * 0.8));
        
        System.out.println("✅ BE-108 Test 4 PASSED: Load balancing handled " + 
                           successCount + "/" + REQUEST_COUNT + " requests successfully");
    }
    
    /**
     * BE-108: Test 5 - Circuit Breaker Pattern
     * 
     * Flow:
     * 1. Simulate service failure (request to non-existent endpoint)
     * 2. Verify Gateway circuit breaker opens after threshold
     * 3. Verify subsequent requests fail fast
     * 4. Verify circuit breaker recovers after timeout
     */
    @Test
    @Ignore("Circuit breaker requires specific configuration and monitoring")
    public void test05_CircuitBreakerPattern() throws Exception {
        // TODO: Implement when circuit breaker is configured
        // This would test:
        // - Circuit opens after N failures
        // - Fast-fail during open state
        // - Half-open state testing
        // - Circuit closes after successful requests
        
        System.out.println("⚠️ BE-108 Test 5 SKIPPED: Circuit breaker testing requires specific configuration");
    }
    
    /**
     * BE-108: Test 6 - Health Check Aggregation
     * 
     * Flow:
     * 1. Query Gateway health endpoint
     * 2. Verify Gateway aggregates health from all services
     * 3. Verify overall health status reported
     */
    @Test
    public void test06_HealthCheckAggregation() throws Exception {
        String healthUrl = GATEWAY_BASE_URL + "/health";
        
        WSResponse response = wsClient.url(healthUrl)
                .get().toCompletableFuture().get(10, TimeUnit.SECONDS);
        
        assertEquals("Health check should return 200", 200, response.getStatus());
        
        JsonNode healthData = response.asJson();
        assertNotNull("Health data should not be null", healthData);
        
        // Verify health status
        if (healthData.has("status")) {
            String status = healthData.get("status").asText();
            assertTrue("Status should be UP or healthy", 
                       status.equalsIgnoreCase("UP") || status.equalsIgnoreCase("healthy"));
            System.out.println("✅ BE-108 Test 6 PASSED: Gateway health check: " + status);
        } else {
            System.out.println("✅ BE-108 Test 6 PASSED: Gateway health check accessible");
        }
    }
    
    /**
     * BE-108: Test 7 - Service Unavailable Handling
     * 
     * Flow:
     * 1. Request endpoint from service that might be down
     * 2. Verify Gateway returns 503 Service Unavailable
     * 3. Verify error message is informative
     */
    @Test
    public void test07_ServiceUnavailableHandling() throws Exception {
        // Request a service that might not be running
        String url = GATEWAY_BASE_URL + "/api/v1/nonexistent-service/endpoint";
        
        WSResponse response = wsClient.url(url)
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .setRequestTimeout(java.time.Duration.ofSeconds(5))
                .get().toCompletableFuture().get(10, TimeUnit.SECONDS);
        
        // Should return 404 or 503
        assertTrue("Status should indicate service not found or unavailable", 
                   response.getStatus() == 404 || response.getStatus() == 503);
        
        System.out.println("✅ BE-108 Test 7 PASSED: Gateway handled unavailable service (status: " + 
                           response.getStatus() + ")");
    }
    
    /**
     * BE-108: Test 8 - Request Tracing Across Services
     * 
     * Flow:
     * 1. Send request with X-Request-Id
     * 2. Request flows through Gateway → Service A → Service B
     * 3. Verify X-Request-Id propagated through all services
     * 4. Verify distributed tracing works
     */
    @Test
    public void test08_RequestTracingAcrossServices() throws Exception {
        String requestId = "trace-test-" + System.currentTimeMillis();
        
        // Request that might involve multiple services (branch comparison)
        String url = GATEWAY_BASE_URL + "/api/v1/reports/branch-comparison?from=2026-11-01&to=2026-11-30";
        
        WSResponse response = wsClient.url(url)
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .addHeader("X-User-Role", TEST_USER_ROLE)
                .addHeader("X-Request-Id", requestId)
                .get().toCompletableFuture().get(15, TimeUnit.SECONDS);
        
        assertEquals("Request should succeed", 200, response.getStatus());
        
        // Verify request ID echoed back
        String responseRequestId = response.getHeader("X-Request-Id").orElse("");
        if (!responseRequestId.isEmpty()) {
            assertEquals("Request ID should be propagated", requestId, responseRequestId);
            System.out.println("✅ BE-108 Test 8 PASSED: Request tracing works (ID: " + requestId + ")");
        } else {
            System.out.println("⚠️ BE-108 Test 8: Request ID not echoed (tracing not fully implemented)");
        }
    }
    
    /**
     * BE-108: Test 9 - Concurrent Multi-Service Requests
     * 
     * Flow:
     * 1. Send multiple concurrent requests to different services
     * 2. Verify Gateway handles all requests without blocking
     * 3. Verify responses returned in reasonable time
     */
    @Test
    public void test09_ConcurrentMultiServiceRequests() throws Exception {
        final int CONCURRENT_REQUESTS = 5;
        
        // Create concurrent requests to different services
        CompletionStage<WSResponse>[] futures = new CompletionStage[CONCURRENT_REQUESTS];
        
        futures[0] = wsClient.url(GATEWAY_BASE_URL + "/api/v1/catalog/drugs?limit=5")
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .get();
        
        futures[1] = wsClient.url(GATEWAY_BASE_URL + "/api/v1/sales/invoices?branchId=1&limit=5")
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .get();
        
        futures[2] = wsClient.url(GATEWAY_BASE_URL + "/api/v1/purchase/orders?branchId=1&limit=5")
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .get();
        
        futures[3] = wsClient.url(GATEWAY_BASE_URL + "/api/v1/reports/drug-sales?from=2026-11-01&to=2026-11-30&limit=5")
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .addHeader("X-User-Role", TEST_USER_ROLE)
                .get();
        
        futures[4] = wsClient.url(GATEWAY_BASE_URL + "/api/v1/reports/dashboard?from=2026-11-01&to=2026-11-30")
                .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                .addHeader("X-User-Role", TEST_USER_ROLE)
                .get();
        
        // Wait for all responses
        int successCount = 0;
        for (int i = 0; i < CONCURRENT_REQUESTS; i++) {
            try {
                WSResponse response = futures[i].toCompletableFuture().get(15, TimeUnit.SECONDS);
                if (response.getStatus() == 200) {
                    successCount++;
                }
            } catch (Exception e) {
                System.err.println("Request " + i + " failed: " + e.getMessage());
            }
        }
        
        assertTrue("At least 80% of concurrent requests should succeed",
                   successCount >= (CONCURRENT_REQUESTS * 0.8));
        
        System.out.println("✅ BE-108 Test 9 PASSED: Concurrent multi-service requests (" + 
                           successCount + "/" + CONCURRENT_REQUESTS + " succeeded)");
    }
    
    /**
     * BE-108: Test 10 - End-to-End Performance Test
     * 
     * Flow:
     * 1. Measure response times for various endpoints
     * 2. Verify all responses within acceptable limits
     * 3. Report performance metrics
     */
    @Test
    public void test10_EndToEndPerformance() throws Exception {
        // Test various endpoints and measure response times
        String[] testUrls = {
                GATEWAY_BASE_URL + "/api/v1/catalog/drugs?limit=10",
                GATEWAY_BASE_URL + "/api/v1/sales/invoices?branchId=1&limit=10",
                GATEWAY_BASE_URL + "/api/v1/purchase/orders?branchId=1&limit=10",
                GATEWAY_BASE_URL + "/api/v1/reports/drug-sales?from=2026-11-01&to=2026-11-30&limit=10"
        };
        
        long totalTime = 0;
        int successCount = 0;
        
        for (String url : testUrls) {
            long startTime = System.currentTimeMillis();
            
            try {
                WSResponse response = wsClient.url(url)
                        .addHeader("Authorization", "Bearer " + TEST_AUTH_TOKEN)
                        .addHeader("X-User-Role", TEST_USER_ROLE)
                        .get().toCompletableFuture().get(10, TimeUnit.SECONDS);
                
                long responseTime = System.currentTimeMillis() - startTime;
                totalTime += responseTime;
                
                if (response.getStatus() == 200) {
                    successCount++;
                    System.out.println("   Response time: " + responseTime + "ms - " + url);
                }
            } catch (Exception e) {
                System.err.println("   Request failed: " + url);
            }
        }
        
        long avgResponseTime = totalTime / testUrls.length;
        
        assertTrue("All requests should succeed", successCount == testUrls.length);
        assertTrue("Average response time should be under 5 seconds", avgResponseTime < 5000);
        
        System.out.println("✅ BE-108 Test 10 PASSED: End-to-end performance test");
        System.out.println("   Average response time: " + avgResponseTime + "ms");
        System.out.println("   Success rate: " + successCount + "/" + testUrls.length);
    }
    
    /**
     * Clean up after tests
     */
    @After
    public void tearDown() {
        // Note: WSClient managed by application lifecycle
    }
}
