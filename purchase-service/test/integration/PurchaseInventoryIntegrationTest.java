package integration;

import clients.InventoryClient;
import clients.InventoryClientException;
import com.typesafe.config.Config;
import com.typesafe.config.ConfigFactory;
import integration.consul.ServiceResolver;
import models.internal.*;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import repository.PurchaseRepository;
import play.db.Database;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Integration test cho Purchase Service → Inventory Service flow.
 * 
 * Tests:
 * - approvePurchaseReceipt() calls Inventory API
 * - confirmSupplierReturn() calls Inventory API
 * - Idempotency handling
 * - Error scenarios
 * 
 * NOTE: Requires Inventory Service to be running on localhost:9003
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class PurchaseInventoryIntegrationTest {
    
    private Database database;
    private PurchaseRepository repository;
    private InventoryClient inventoryClient;
    
    private int testBranchId = 1;
    private int testSupplierId = 1;
    private int testUserId = 1;
    private int testDrugId;
    private long testReceiptId;
    private long testLotId;
    
    @Before
    public void setup() throws Exception {
        // Setup database connection
        Config config = ConfigFactory.parseString(
            "db.default.driver=\"com.microsoft.sqlserver.jdbc.SQLServerDriver\"\n" +
            "db.default.url=\"jdbc:sqlserver://127.0.0.1:1433;databaseName=PharmacyManagementSOA;encrypt=false\"\n" +
            "db.default.username=\"sa\"\n" +
            "db.default.password=\"123456\"\n" +
            "inventory.service.name=\"inventory-service\"\n" +
            "inventory.service.timeout-ms=5000\n" +
            "internal.service-token=\"TUw3+6/EOjwCpQ8/o94tSXTTXt9fo9FhD9Q4DyKSkdU4OJxaMJM2ACieKS6bprgY\""
        );
        
        // Create mock database
        database = new play.db.DefaultDatabase("default", config) {
            @Override
            public Connection getConnection() {
                try {
                    Class.forName("com.microsoft.sqlserver.jdbc.SQLServerDriver");
                    return DriverManager.getConnection(
                        "jdbc:sqlserver://127.0.0.1:1433;databaseName=PharmacyManagementSOA;encrypt=false",
                        "sa", "123456"
                    );
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
        };
        
        // Create mock ServiceResolver for Consul
        ServiceResolver resolver = new ServiceResolver() {
            @Override
            public java.util.Optional<com.ecwid.consul.v1.health.model.HealthService> resolve(String serviceName) {
                // Mock Inventory Service instance
                com.ecwid.consul.v1.health.model.HealthService service = 
                    new com.ecwid.consul.v1.health.model.HealthService();
                com.ecwid.consul.v1.health.model.HealthService.Service svc = 
                    new com.ecwid.consul.v1.health.model.HealthService.Service();
                svc.setAddress("127.0.0.1");
                svc.setPort(9003);
                service.setService(svc);
                return java.util.Optional.of(service);
            }
        };
        
        inventoryClient = new InventoryClient(resolver, config);
        repository = new PurchaseRepository(database, inventoryClient);
        
        // Create test data
        try (Connection c = database.getConnection()) {
            // Create test drug
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO catalog.Drugs(DrugName,IsActive) OUTPUT INSERTED.DrugId VALUES(?,1)")) {
                ps.setString(1, "Test Drug Purchase " + System.currentTimeMillis());
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    rs.next();
                    testDrugId = rs.getInt(1);
                }
            }
        }
    }
    
    @After
    public void cleanup() throws Exception {
        try (Connection c = database.getConnection()) {
            // Cleanup in reverse FK order
            if (testLotId > 0) {
                c.prepareStatement("DELETE FROM inventory.StockLedger WHERE LotId=" + testLotId).executeUpdate();
                c.prepareStatement("DELETE FROM inventory.StockByLot WHERE LotId=" + testLotId).executeUpdate();
                c.prepareStatement("DELETE FROM inventory.DrugLots WHERE LotId=" + testLotId).executeUpdate();
            }
            if (testReceiptId > 0) {
                c.prepareStatement("DELETE FROM purchase.PurchaseReceiptDetails WHERE PurchaseReceiptId=" + testReceiptId).executeUpdate();
                c.prepareStatement("DELETE FROM purchase.PurchaseReceipts WHERE PurchaseReceiptId=" + testReceiptId).executeUpdate();
            }
            c.prepareStatement("DELETE FROM catalog.Drugs WHERE DrugId=" + testDrugId).executeUpdate();
            
            // Cleanup idempotency
            c.prepareStatement("DELETE FROM inventory.InternalRequestIdempotency WHERE IdempotencyKey LIKE 'receipt-" + testReceiptId + "%'").executeUpdate();
        }
    }
    
    @Test
    public void testApprovePurchaseReceipt_CallsInventoryAPI_Success() throws Exception {
        // Create draft receipt
        try (Connection c = database.getConnection()) {
            c.setAutoCommit(false);
            
            // Insert receipt
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO purchase.PurchaseReceipts(OrderCode,SupplierId,BranchId,CreatedBy,OrderDate,Status) " +
                    "OUTPUT INSERTED.PurchaseReceiptId VALUES(?,?,?,?,GETDATE(),'DRAFT')")) {
                ps.setString(1, "TEST-RCV-" + System.currentTimeMillis());
                ps.setInt(2, testSupplierId);
                ps.setInt(3, testBranchId);
                ps.setInt(4, testUserId);
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    rs.next();
                    testReceiptId = rs.getLong(1);
                }
            }
            
            // Insert detail
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO purchase.PurchaseReceiptDetails" +
                    "(PurchaseReceiptId,DrugId,LotNumber,ExpiryDate,ManufactureDate,QuantityBase,UnitCostBase) " +
                    "VALUES(?,?,?,DATEADD(YEAR,2,GETDATE()),DATEADD(MONTH,-1,GETDATE()),50,25000)")) {
                ps.setLong(1, testReceiptId);
                ps.setInt(2, testDrugId);
                ps.setString(3, "LOT-INTEG-" + System.currentTimeMillis());
                ps.executeUpdate();
            }
            
            c.commit();
        }
        
        // Approve receipt (this should call Inventory API)
        boolean success = repository.updatePurchaseReceiptStatus(testReceiptId, "APPROVED", testUserId);
        assertTrue("Approval should succeed", success);
        
        // Verify receipt status updated
        try (Connection c = database.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT Status,ApprovedBy FROM purchase.PurchaseReceipts WHERE PurchaseReceiptId=?")) {
                ps.setLong(1, testReceiptId);
                try (ResultSet rs = ps.executeQuery()) {
                    assertTrue(rs.next());
                    assertEquals("APPROVED", rs.getString("Status"));
                    assertEquals(testUserId, rs.getInt("ApprovedBy"));
                }
            }
            
            // Verify lot created in Inventory schema (by Inventory Service)
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT LotId FROM inventory.DrugLots WHERE DrugId=? AND BranchId=?")) {
                ps.setInt(1, testDrugId);
                ps.setInt(2, testBranchId);
                try (ResultSet rs = ps.executeQuery()) {
                    assertTrue("Lot should be created by Inventory Service", rs.next());
                    testLotId = rs.getLong("LotId");
                }
            }
            
            // Verify stock updated
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT QuantityBase FROM inventory.StockByLot WHERE LotId=?")) {
                ps.setLong(1, testLotId);
                try (ResultSet rs = ps.executeQuery()) {
                    assertTrue(rs.next());
                    assertEquals(50, rs.getBigDecimal("QuantityBase").intValue());
                }
            }
            
            // Verify ledger entry
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT TransactionType,QuantityChange FROM inventory.StockLedger WHERE LotId=?")) {
                ps.setLong(1, testLotId);
                try (ResultSet rs = ps.executeQuery()) {
                    assertTrue(rs.next());
                    assertEquals("PURCHASE_IN", rs.getString("TransactionType"));
                    assertEquals(50, rs.getBigDecimal("QuantityChange").intValue());
                }
            }
        }
    }
    
    @Test
    public void testApprovePurchaseReceipt_Idempotency() throws Exception {
        // Create and approve receipt first time
        testApprovePurchaseReceipt_CallsInventoryAPI_Success();
        
        // Try to approve again (should be idempotent - no duplicate stock)
        int stockBefore;
        try (Connection c = database.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT QuantityBase FROM inventory.StockByLot WHERE LotId=?")) {
                ps.setLong(1, testLotId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    stockBefore = rs.getBigDecimal("QuantityBase").intValue();
                }
            }
        }
        
        // Second approval attempt (should fail at status check)
        try {
            repository.updatePurchaseReceiptStatus(testReceiptId, "APPROVED", testUserId);
            fail("Should not allow re-approval");
        } catch (IllegalArgumentException e) {
            // Expected: "Invalid receipt status transition"
            assertTrue(e.getMessage().contains("transition"));
        }
        
        // Verify stock unchanged
        try (Connection c = database.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT QuantityBase FROM inventory.StockByLot WHERE LotId=?")) {
                ps.setLong(1, testLotId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    int stockAfter = rs.getBigDecimal("QuantityBase").intValue();
                    assertEquals("Stock should not change", stockBefore, stockAfter);
                }
            }
        }
    }
    
    @Test
    public void testConfirmSupplierReturn_CallsInventoryAPI_Success() throws Exception {
        // Setup: Create lot with stock first
        testApprovePurchaseReceipt_CallsInventoryAPI_Success();
        
        // Create supplier return
        long returnId;
        try (Connection c = database.getConnection()) {
            c.setAutoCommit(false);
            
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO purchase.SupplierReturns(ReturnCode,SupplierId,BranchId,CreatedBy,ReturnDate,Status,Reason) " +
                    "OUTPUT INSERTED.SupplierReturnId VALUES(?,?,?,?,GETDATE(),'DRAFT','Damaged')")) {
                ps.setString(1, "TEST-RET-" + System.currentTimeMillis());
                ps.setInt(2, testSupplierId);
                ps.setInt(3, testBranchId);
                ps.setInt(4, testUserId);
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    rs.next();
                    returnId = rs.getLong(1);
                }
            }
            
            // Insert return detail
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO purchase.SupplierReturnDetails(SupplierReturnId,LotId,QuantityBase,UnitCostBase) " +
                    "VALUES(?,?,?,?)")) {
                ps.setLong(1, returnId);
                ps.setLong(2, testLotId);
                ps.setBigDecimal(3, new BigDecimal("20"));
                ps.setBigDecimal(4, new BigDecimal("25000"));
                ps.executeUpdate();
            }
            
            c.commit();
        }
        
        // Get stock before
        int stockBefore;
        try (Connection c = database.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT QuantityBase FROM inventory.StockByLot WHERE LotId=?")) {
                ps.setLong(1, testLotId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    stockBefore = rs.getBigDecimal("QuantityBase").intValue();
                }
            }
        }
        
        // Confirm supplier return (calls Inventory API)
        boolean success = repository.confirmSupplierReturn(returnId, testUserId);
        assertTrue("Confirm should succeed", success);
        
        // Verify return status
        try (Connection c = database.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT Status FROM purchase.SupplierReturns WHERE SupplierReturnId=?")) {
                ps.setLong(1, returnId);
                try (ResultSet rs = ps.executeQuery()) {
                    assertTrue(rs.next());
                    assertEquals("APPROVED", rs.getString("Status"));
                }
            }
            
            // Verify stock reduced
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT QuantityBase FROM inventory.StockByLot WHERE LotId=?")) {
                ps.setLong(1, testLotId);
                try (ResultSet rs = ps.executeQuery()) {
                    assertTrue(rs.next());
                    int stockAfter = rs.getBigDecimal("QuantityBase").intValue();
                    assertEquals("Stock should decrease by 20", stockBefore - 20, stockAfter);
                }
            }
            
            // Verify ledger entry
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT COUNT(*) FROM inventory.StockLedger " +
                    "WHERE LotId=? AND TransactionType='SUPPLIER_RETURN' AND QuantityChange<0")) {
                ps.setLong(1, testLotId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    assertTrue("Ledger entry should exist", rs.getInt(1) > 0);
                }
            }
            
            // Cleanup return
            c.prepareStatement("DELETE FROM purchase.SupplierReturnDetails WHERE SupplierReturnId=" + returnId).executeUpdate();
            c.prepareStatement("DELETE FROM purchase.SupplierReturns WHERE SupplierReturnId=" + returnId).executeUpdate();
        }
    }
    
    @Test
    public void testInventoryClient_DirectCall() throws Exception {
        // Test InventoryClient directly
        PurchaseReceiptRequest request = new PurchaseReceiptRequest(
            "test-direct-" + System.currentTimeMillis(),
            999999,
            testBranchId,
            testUserId,
            "PURCHASE_IN",
            new ArrayList<>(),
            "Direct test"
        );
        
        // Add item
        List<PurchaseReceiptItem> items = new ArrayList<>();
        items.add(new PurchaseReceiptItem(
            1, testDrugId, "LOT-DIRECT-" + System.currentTimeMillis(),
            null, "2026-12-31", new BigDecimal("10"), new BigDecimal("50000")
        ));
        request.setItems(items);
        
        try {
            PurchaseReceiptResponse response = inventoryClient.receiveGoods(request);
            assertNotNull(response);
            assertTrue(response.isSuccess());
            assertEquals(999999, response.getReceiptId());
            assertNotNull(response.getLotsCreated());
            assertTrue(response.getLotsCreated().size() > 0);
            
            // Cleanup
            long lotId = response.getLotsCreated().get(0).getLotId();
            try (Connection c = database.getConnection()) {
                c.prepareStatement("DELETE FROM inventory.StockLedger WHERE LotId=" + lotId).executeUpdate();
                c.prepareStatement("DELETE FROM inventory.StockByLot WHERE LotId=" + lotId).executeUpdate();
                c.prepareStatement("DELETE FROM inventory.DrugLots WHERE LotId=" + lotId).executeUpdate();
            }
        } catch (InventoryClientException e) {
            if (e.getStatusCode() == 503) {
                System.out.println("SKIP: Inventory Service not running (expected in CI)");
            } else {
                throw e;
            }
        }
    }
}
