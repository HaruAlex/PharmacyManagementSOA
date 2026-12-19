package integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import play.Application;
import play.inject.guice.GuiceApplicationBuilder;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;
import play.test.WithApplication;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.Assert.*;
import static play.mvc.Http.Status.*;
import static play.test.Helpers.*;

/**
 * Integration test cho Internal Inventory API endpoints.
 * 
 * Tests full flow: Purchase Service → Inventory Service
 * - POST /internal/v1/inventory/receipts
 * - POST /internal/v1/inventory/supplier-returns
 * - Idempotency handling
 * - Error scenarios
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class InternalInventoryIntegrationTest extends WithApplication {
    
    private static final String SERVICE_TOKEN = "TUw3+6/EOjwCpQ8/o94tSXTTXt9fo9FhD9Q4DyKSkdU4OJxaMJM2ACieKS6bprgY";
    private static final ObjectMapper mapper = new ObjectMapper();
    
    private long testReceiptId;
    private long testReturnId;
    private int testBranchId = 1;
    private int testDrugId;
    private long testLotId;
    
    @Override
    protected Application provideApplication() {
        return new GuiceApplicationBuilder()
                .configure("internal.service-token", SERVICE_TOKEN)
                .build();
    }
    
    @Before
    public void setup() throws Exception {
        // Setup test data
        try (Connection c = app.injector().instanceOf(play.db.Database.class).getConnection()) {
            // Create test drug
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO catalog.Drugs(DrugName,IsActive) OUTPUT INSERTED.DrugId VALUES(?,1)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, "Test Drug " + System.currentTimeMillis());
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    rs.next();
                    testDrugId = rs.getInt(1);
                }
            }
            
            // Create test receipt (in purchase schema - simulating Purchase Service)
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO purchase.PurchaseReceipts(OrderCode,SupplierId,BranchId,CreatedBy,OrderDate,Status) " +
                    "OUTPUT INSERTED.PurchaseReceiptId VALUES(?,1,?,1,GETDATE(),'DRAFT')",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, "TEST-RECEIPT-" + System.currentTimeMillis());
                ps.setInt(2, testBranchId);
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    rs.next();
                    testReceiptId = rs.getLong(1);
                }
            }
            
            // Create test receipt detail
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO purchase.PurchaseReceiptDetails" +
                    "(PurchaseReceiptId,DrugId,LotNumber,ExpiryDate,QuantityBase,UnitCostBase) " +
                    "VALUES(?,?,?,DATEADD(YEAR,1,GETDATE()),100,50000)")) {
                ps.setLong(1, testReceiptId);
                ps.setInt(2, testDrugId);
                ps.setString(3, "LOT-TEST-" + System.currentTimeMillis());
                ps.executeUpdate();
            }
        }
    }
    
    @After
    public void cleanup() throws Exception {
        // Cleanup test data
        try (Connection c = app.injector().instanceOf(play.db.Database.class).getConnection()) {
            // Delete in reverse order of foreign keys
            c.prepareStatement("DELETE FROM inventory.StockLedger WHERE DrugId=" + testDrugId).executeUpdate();
            c.prepareStatement("DELETE FROM inventory.StockByLot WHERE LotId=" + testLotId).executeUpdate();
            c.prepareStatement("DELETE FROM inventory.DrugLots WHERE DrugId=" + testDrugId).executeUpdate();
            c.prepareStatement("DELETE FROM purchase.PurchaseReceiptDetails WHERE PurchaseReceiptId=" + testReceiptId).executeUpdate();
            c.prepareStatement("DELETE FROM purchase.PurchaseReceipts WHERE PurchaseReceiptId=" + testReceiptId).executeUpdate();
            if (testReturnId > 0) {
                c.prepareStatement("DELETE FROM purchase.SupplierReturnDetails WHERE SupplierReturnId=" + testReturnId).executeUpdate();
                c.prepareStatement("DELETE FROM purchase.SupplierReturns WHERE SupplierReturnId=" + testReturnId).executeUpdate();
            }
            c.prepareStatement("DELETE FROM catalog.Drugs WHERE DrugId=" + testDrugId).executeUpdate();
            
            // Cleanup idempotency records
            c.prepareStatement("DELETE FROM inventory.InternalRequestIdempotency WHERE IdempotencyKey LIKE 'test-%'").executeUpdate();
        }
    }
    
    @Test
    public void testReceiveGoods_Success() throws Exception {
        // Build request JSON
        String requestBody = String.format(
            "{" +
            "\"idempotencyKey\":\"test-receipt-%d\"," +
            "\"receiptId\":%d," +
            "\"branchId\":%d," +
            "\"createdBy\":1," +
            "\"action\":\"PURCHASE_IN\"," +
            "\"items\":[{" +
                "\"detailId\":1," +
                "\"drugId\":%d," +
                "\"lotNumber\":\"LOT-TEST-%d\"," +
                "\"expiryDate\":\"2025-12-31\"," +
                "\"quantityBase\":100," +
                "\"unitCostBase\":50000" +
            "}]," +
            "\"note\":\"Test receipt\"" +
            "}",
            testReceiptId, testReceiptId, testBranchId, testDrugId, System.currentTimeMillis()
        );
        
        // Make request
        Http.RequestBuilder request = Helpers.fakeRequest()
                .method(POST)
                .uri("/internal/v1/inventory/receipts")
                .header("Authorization", "Bearer " + SERVICE_TOKEN)
                .header("Content-Type", "application/json")
                .bodyJson(mapper.readTree(requestBody));
        
        Result result = route(app, request);
        
        // Verify response
        assertEquals(OK, result.status());
        
        JsonNode response = mapper.readTree(contentAsString(result));
        assertTrue(response.get("success").asBoolean());
        assertEquals(testReceiptId, response.get("receiptId").asLong());
        assertTrue(response.has("lotsCreated"));
        assertTrue(response.get("lotsCreated").isArray());
        assertTrue(response.get("lotsCreated").size() > 0);
        
        // Verify lot created
        JsonNode lotInfo = response.get("lotsCreated").get(0);
        testLotId = lotInfo.get("lotId").asLong();
        assertTrue(testLotId > 0);
        assertEquals(testDrugId, lotInfo.get("drugId").asInt());
        assertEquals("100", lotInfo.get("quantityAdded").asText());
        
        // Verify database state
        try (Connection c = app.injector().instanceOf(play.db.Database.class).getConnection()) {
            // Check DrugLots
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT COUNT(*) FROM inventory.DrugLots WHERE LotId=? AND DrugId=?")) {
                ps.setLong(1, testLotId);
                ps.setInt(2, testDrugId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    assertEquals(1, rs.getInt(1));
                }
            }
            
            // Check StockByLot
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT QuantityBase FROM inventory.StockByLot WHERE LotId=?")) {
                ps.setLong(1, testLotId);
                try (ResultSet rs = ps.executeQuery()) {
                    assertTrue(rs.next());
                    assertEquals(100, rs.getBigDecimal(1).intValue());
                }
            }
            
            // Check StockLedger
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT COUNT(*) FROM inventory.StockLedger WHERE LotId=? AND TransactionType='PURCHASE_IN'")) {
                ps.setLong(1, testLotId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    assertEquals(1, rs.getInt(1));
                }
            }
        }
    }
    
    @Test
    public void testReceiveGoods_Idempotency_ReturnsCachedResponse() throws Exception {
        String idempotencyKey = "test-receipt-idempotent-" + System.currentTimeMillis();
        
        String requestBody = String.format(
            "{" +
            "\"idempotencyKey\":\"%s\"," +
            "\"receiptId\":%d," +
            "\"branchId\":%d," +
            "\"createdBy\":1," +
            "\"action\":\"PURCHASE_IN\"," +
            "\"items\":[{" +
                "\"detailId\":1," +
                "\"drugId\":%d," +
                "\"lotNumber\":\"LOT-TEST-IDEMPOTENT-%d\"," +
                "\"expiryDate\":\"2025-12-31\"," +
                "\"quantityBase\":100," +
                "\"unitCostBase\":50000" +
            "}]," +
            "\"note\":\"Test idempotency\"" +
            "}",
            idempotencyKey, testReceiptId, testBranchId, testDrugId, System.currentTimeMillis()
        );
        
        Http.RequestBuilder request1 = Helpers.fakeRequest()
                .method(POST)
                .uri("/internal/v1/inventory/receipts")
                .header("Authorization", "Bearer " + SERVICE_TOKEN)
                .header("Content-Type", "application/json")
                .bodyJson(mapper.readTree(requestBody));
        
        // First request
        Result result1 = route(app, request1);
        assertEquals(OK, result1.status());
        JsonNode response1 = mapper.readTree(contentAsString(result1));
        assertTrue(response1.get("success").asBoolean());
        testLotId = response1.get("lotsCreated").get(0).get("lotId").asLong();
        
        // Second request with same idempotency key
        Http.RequestBuilder request2 = Helpers.fakeRequest()
                .method(POST)
                .uri("/internal/v1/inventory/receipts")
                .header("Authorization", "Bearer " + SERVICE_TOKEN)
                .header("Content-Type", "application/json")
                .bodyJson(mapper.readTree(requestBody));
        
        Result result2 = route(app, request2);
        assertEquals(OK, result2.status());
        JsonNode response2 = mapper.readTree(contentAsString(result2));
        
        // Should return exact same response
        assertEquals(response1.toString(), response2.toString());
        
        // Verify only 1 lot created (not 2)
        try (Connection c = app.injector().instanceOf(play.db.Database.class).getConnection()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT COUNT(*) FROM inventory.DrugLots WHERE DrugId=?")) {
                ps.setInt(1, testDrugId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    assertEquals(1, rs.getInt(1));
                }
            }
        }
    }
    
    @Test
    public void testReceiveGoods_Unauthorized() {
        Http.RequestBuilder request = Helpers.fakeRequest()
                .method(POST)
                .uri("/internal/v1/inventory/receipts")
                .header("Content-Type", "application/json")
                .bodyJson(mapper.createObjectNode()
                    .put("idempotencyKey", "test-unauthorized")
                    .put("receiptId", testReceiptId));
        
        Result result = route(app, request);
        assertEquals(UNAUTHORIZED, result.status());
    }
    
    @Test
    public void testReceiveGoods_InvalidToken() {
        Http.RequestBuilder request = Helpers.fakeRequest()
                .method(POST)
                .uri("/internal/v1/inventory/receipts")
                .header("Authorization", "Bearer INVALID_TOKEN")
                .header("Content-Type", "application/json")
                .bodyJson(mapper.createObjectNode()
                    .put("idempotencyKey", "test-invalid-token")
                    .put("receiptId", testReceiptId));
        
        Result result = route(app, request);
        assertEquals(UNAUTHORIZED, result.status());
    }
    
    @Test
    public void testReceiveGoods_MissingIdempotencyKey() throws Exception {
        String requestBody = String.format(
            "{" +
            "\"receiptId\":%d," +
            "\"branchId\":%d," +
            "\"createdBy\":1," +
            "\"items\":[]" +
            "}",
            testReceiptId, testBranchId
        );
        
        Http.RequestBuilder request = Helpers.fakeRequest()
                .method(POST)
                .uri("/internal/v1/inventory/receipts")
                .header("Authorization", "Bearer " + SERVICE_TOKEN)
                .header("Content-Type", "application/json")
                .bodyJson(mapper.readTree(requestBody));
        
        Result result = route(app, request);
        assertEquals(BAD_REQUEST, result.status());
        
        String responseBody = contentAsString(result);
        assertTrue(responseBody.contains("idempotencyKey"));
    }
    
    @Test
    public void testHealthEndpoint() {
        Http.RequestBuilder request = Helpers.fakeRequest()
                .method(GET)
                .uri("/internal/v1/inventory/health");
        
        Result result = route(app, request);
        assertEquals(OK, result.status());
        
        String responseBody = contentAsString(result);
        assertTrue(responseBody.contains("ok") || responseBody.contains("healthy"));
    }
}
