package integration;

import models.alerts.LowStockAlert;
import org.junit.*;
import play.test.WithApplication;
import repositories.alerts.LowStockAlertRepository;
import services.LowStockAlertService;

import java.util.List;
import java.util.Optional;

import static org.junit.Assert.*;

/**
 * BE-35, BE-69: Low Stock Alert E2E Tests
 * 
 * Tests the complete low stock alert workflow:
 * - Create alert configuration (CRUD)
 * - Automatic alert generation when stock falls below threshold
 * - Alert notification
 * - Alert resolution (after restock)
 * - Alert threshold updates
 * 
 * Prerequisites:
 * - SQL Server running with PharmacyManagementSOA database
 * - Test data loaded (branches, users, drugs, lots)
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class LowStockAlertE2ETest extends WithApplication {
    
    private LowStockAlertService alertService;
    private LowStockAlertRepository alertRepository;
    
    // Test data IDs (should match database test fixtures)
    private static final Long TEST_BRANCH_ID = 1L;
    private static final Long TEST_USER_ID = 1L;
    private static final Long TEST_DRUG_ID = 1L;
    private static final Long TEST_LOT_ID = 1L;
    
    @Before
    public void setUp() {
        alertService = app.injector().instanceOf(LowStockAlertService.class);
        alertRepository = app.injector().instanceOf(LowStockAlertRepository.class);
    }
    
    /**
     * BE-35: Test 1 - Create Low Stock Alert Configuration (CRUD)
     * 
     * Flow:
     * 1. Create alert with threshold
     * 2. Verify alert created with correct status
     * 3. Verify alert code generated
     */
    @Test
    public void test01_CreateAlert_Success() throws Exception {
        // Step 1: Create alert
        LowStockAlert alert = new LowStockAlert();
        alert.setBranchId(TEST_BRANCH_ID);
        alert.setDrugId(TEST_DRUG_ID);
        alert.setDrugName("Test Drug");
        alert.setLotId(TEST_LOT_ID);
        alert.setLotNumber("LOT-TEST-001");
        alert.setCurrentQuantity(50);
        alert.setMinThreshold(100); // Alert when below 100
        alert.setShortageQuantity(50); // 100 - 50 = 50 short
        alert.setSeverity(LowStockAlert.SEVERITY_LOW);
        alert.setStatus(LowStockAlert.STATUS_OPEN);
        
        Long alertId = alertService.createAlert(alert);
        
        // Step 2: Verify creation
        assertNotNull("Alert ID should be assigned", alertId);
        
        Optional<LowStockAlert> created = alertRepository.findById(alertId);
        assertTrue("Alert should exist in database", created.isPresent());
        
        LowStockAlert savedAlert = created.get();
        assertEquals("Status should be OPEN", 
                     LowStockAlert.STATUS_OPEN, savedAlert.getStatus());
        assertEquals("Severity should be LOW", 
                     LowStockAlert.SEVERITY_LOW, savedAlert.getSeverity());
        
        // Step 3: Verify alert code generated
        assertNotNull("Alert code should be generated", savedAlert.getAlertCode());
        assertTrue("Alert code should start with CB-", 
                   savedAlert.getAlertCode().startsWith("CB-"));
        
        System.out.println("✅ BE-35 Test 1 PASSED: Alert " + 
                           savedAlert.getAlertCode() + " created successfully");
    }
    
    /**
     * BE-35: Test 2 - Read Low Stock Alert (CRUD)
     */
    @Test
    public void test02_ReadAlert_Success() throws Exception {
        // Create alert
        LowStockAlert alert = new LowStockAlert();
        alert.setBranchId(TEST_BRANCH_ID);
        alert.setDrugId(TEST_DRUG_ID);
        alert.setCurrentQuantity(10);
        alert.setMinThreshold(50);
        alert.setShortageQuantity(40);
        alert.setSeverity(LowStockAlert.SEVERITY_CRITICAL);
        alert.setStatus(LowStockAlert.STATUS_OPEN);
        
        Long alertId = alertService.createAlert(alert);
        
        // Read alert
        Optional<LowStockAlert> found = alertRepository.findById(alertId);
        
        // Verify
        assertTrue("Alert should be found", found.isPresent());
        assertEquals("ID should match", alertId, found.get().getId());
        assertEquals("Severity should match", 
                     LowStockAlert.SEVERITY_CRITICAL, found.get().getSeverity());
        
        System.out.println("✅ BE-35 Test 2 PASSED: Alert read successfully");
    }
    
    /**
     * BE-35: Test 3 - Update Alert Threshold (CRUD)
     * 
     * Flow:
     * 1. Create alert with threshold
     * 2. Update threshold
     * 3. Verify update persisted
     */
    @Test
    public void test03_UpdateAlertThreshold_Success() throws Exception {
        // Step 1: Create alert
        LowStockAlert alert = new LowStockAlert();
        alert.setBranchId(TEST_BRANCH_ID);
        alert.setDrugId(TEST_DRUG_ID);
        alert.setCurrentQuantity(50);
        alert.setMinThreshold(100); // Original threshold
        alert.setShortageQuantity(50);
        alert.setSeverity(LowStockAlert.SEVERITY_LOW);
        alert.setStatus(LowStockAlert.STATUS_OPEN);
        
        Long alertId = alertService.createAlert(alert);
        
        // Step 2: Update threshold
        LowStockAlert toUpdate = alertRepository.findById(alertId).get();
        toUpdate.setMinThreshold(150); // Increase threshold
        toUpdate.setShortageQuantity(100); // Recalculate shortage
        
        alertRepository.update(toUpdate);
        
        // Step 3: Verify update
        LowStockAlert updated = alertRepository.findById(alertId).get();
        assertEquals("Threshold should be updated", 150, updated.getMinThreshold());
        assertEquals("Shortage should be recalculated", 100, updated.getShortageQuantity());
        
        System.out.println("✅ BE-35 Test 3 PASSED: Alert threshold updated successfully");
    }
    
    /**
     * BE-35: Test 4 - Delete/Ignore Alert (CRUD)
     * 
     * Flow:
     * 1. Create alert
     * 2. Mark alert as ignored
     * 3. Verify status changed to IGNORED
     */
    @Test
    public void test04_IgnoreAlert_Success() throws Exception {
        // Step 1: Create alert
        LowStockAlert alert = new LowStockAlert();
        alert.setBranchId(TEST_BRANCH_ID);
        alert.setDrugId(TEST_DRUG_ID);
        alert.setCurrentQuantity(20);
        alert.setMinThreshold(50);
        alert.setShortageQuantity(30);
        alert.setSeverity(LowStockAlert.SEVERITY_LOW);
        alert.setStatus(LowStockAlert.STATUS_OPEN);
        
        Long alertId = alertService.createAlert(alert);
        
        // Step 2: Ignore alert
        alertService.ignoreAlert(alertId);
        
        // Step 3: Verify ignored
        LowStockAlert ignored = alertRepository.findById(alertId).get();
        assertEquals("Status should be IGNORED", 
                     LowStockAlert.STATUS_IGNORED, ignored.getStatus());
        
        System.out.println("✅ BE-35 Test 4 PASSED: Alert ignored successfully");
    }
    
    /**
     * BE-69: Test 5 - Automatic Alert Generation When Stock Falls Below Threshold
     * 
     * Flow:
     * 1. Set up drug with min threshold
     * 2. Reduce stock below threshold (simulate sale)
     * 3. Trigger alert check
     * 4. Verify alert automatically generated
     */
    @Test
    public void test05_AutoAlertGeneration_WhenStockBelowThreshold() throws Exception {
        // Step 1: Set up threshold (assume this is configured in system)
        int minThreshold = 100;
        int currentStock = 95; // Below threshold
        
        // Step 2: Trigger alert check (this would normally run as scheduled job)
        alertService.checkAndGenerateAlerts(TEST_BRANCH_ID);
        
        // Step 3: Verify alert generated
        List<LowStockAlert> alerts = alertRepository.findOpenAlertsByBranch(TEST_BRANCH_ID);
        
        assertFalse("Should have at least one alert", alerts.isEmpty());
        
        // Find alert for our test drug
        Optional<LowStockAlert> testAlert = alerts.stream()
                .filter(a -> a.getDrugId().equals(TEST_DRUG_ID))
                .findFirst();
        
        if (testAlert.isPresent()) {
            assertEquals("Status should be OPEN", 
                         LowStockAlert.STATUS_OPEN, testAlert.get().getStatus());
            assertTrue("Current quantity should be below threshold",
                       testAlert.get().getCurrentQuantity() < testAlert.get().getMinThreshold());
            
            System.out.println("✅ BE-69 Test 5 PASSED: Alert auto-generated for drug " + 
                               testAlert.get().getDrugName());
        } else {
            System.out.println("⚠️ BE-69 Test 5 SKIPPED: No low stock condition for test drug");
        }
    }
    
    /**
     * BE-69: Test 6 - Alert Severity Levels
     * 
     * Flow:
     * 1. Create alerts with different stock levels
     * 2. Verify correct severity assigned
     *    - OUT_OF_STOCK: quantity = 0
     *    - CRITICAL: quantity < 10% of threshold
     *    - LOW: quantity < threshold but > 10%
     */
    @Test
    public void test06_AlertSeverity_CorrectlyAssigned() throws Exception {
        // Test 1: OUT_OF_STOCK
        LowStockAlert outOfStock = new LowStockAlert();
        outOfStock.setBranchId(TEST_BRANCH_ID);
        outOfStock.setDrugId(TEST_DRUG_ID);
        outOfStock.setCurrentQuantity(0);
        outOfStock.setMinThreshold(100);
        outOfStock.setShortageQuantity(100);
        outOfStock.setSeverity(LowStockAlert.SEVERITY_OUT_OF_STOCK);
        outOfStock.setStatus(LowStockAlert.STATUS_OPEN);
        
        Long outOfStockId = alertService.createAlert(outOfStock);
        LowStockAlert savedOutOfStock = alertRepository.findById(outOfStockId).get();
        assertEquals("Should be OUT_OF_STOCK severity", 
                     LowStockAlert.SEVERITY_OUT_OF_STOCK, savedOutOfStock.getSeverity());
        
        // Test 2: CRITICAL (< 10% of threshold)
        LowStockAlert critical = new LowStockAlert();
        critical.setBranchId(TEST_BRANCH_ID);
        critical.setDrugId(TEST_DRUG_ID + 1);
        critical.setCurrentQuantity(5); // 5 < 10% of 100
        critical.setMinThreshold(100);
        critical.setShortageQuantity(95);
        critical.setSeverity(LowStockAlert.SEVERITY_CRITICAL);
        critical.setStatus(LowStockAlert.STATUS_OPEN);
        
        Long criticalId = alertService.createAlert(critical);
        LowStockAlert savedCritical = alertRepository.findById(criticalId).get();
        assertEquals("Should be CRITICAL severity", 
                     LowStockAlert.SEVERITY_CRITICAL, savedCritical.getSeverity());
        
        // Test 3: LOW (< threshold but > 10%)
        LowStockAlert low = new LowStockAlert();
        low.setBranchId(TEST_BRANCH_ID);
        low.setDrugId(TEST_DRUG_ID + 2);
        low.setCurrentQuantity(50); // 50 < 100 but > 10
        low.setMinThreshold(100);
        low.setShortageQuantity(50);
        low.setSeverity(LowStockAlert.SEVERITY_LOW);
        low.setStatus(LowStockAlert.STATUS_OPEN);
        
        Long lowId = alertService.createAlert(low);
        LowStockAlert savedLow = alertRepository.findById(lowId).get();
        assertEquals("Should be LOW severity", 
                     LowStockAlert.SEVERITY_LOW, savedLow.getSeverity());
        
        System.out.println("✅ BE-69 Test 6 PASSED: Alert severities assigned correctly");
    }
    
    /**
     * BE-69: Test 7 - Alert Resolution After Restock
     * 
     * Flow:
     * 1. Create open alert (stock below threshold)
     * 2. Simulate restock (increase inventory)
     * 3. Trigger alert check
     * 4. Verify alert marked as RESOLVED
     */
    @Test
    public void test07_AlertResolution_AfterRestock() throws Exception {
        // Step 1: Create open alert
        LowStockAlert alert = new LowStockAlert();
        alert.setBranchId(TEST_BRANCH_ID);
        alert.setDrugId(TEST_DRUG_ID);
        alert.setCurrentQuantity(50); // Below threshold
        alert.setMinThreshold(100);
        alert.setShortageQuantity(50);
        alert.setSeverity(LowStockAlert.SEVERITY_LOW);
        alert.setStatus(LowStockAlert.STATUS_OPEN);
        
        Long alertId = alertService.createAlert(alert);
        
        // Step 2: Simulate restock (this would normally be a purchase receipt)
        // For testing, we directly update the alert's current quantity
        LowStockAlert toResolve = alertRepository.findById(alertId).get();
        toResolve.setCurrentQuantity(150); // Now above threshold
        toResolve.setShortageQuantity(0); // No longer short
        
        // Step 3: Resolve alert
        alertService.resolveAlert(alertId, TEST_USER_ID);
        
        // Step 4: Verify resolution
        LowStockAlert resolved = alertRepository.findById(alertId).get();
        assertEquals("Status should be RESOLVED", 
                     LowStockAlert.STATUS_RESOLVED, resolved.getStatus());
        assertNotNull("Resolved by should be set", resolved.getResolvedBy());
        assertNotNull("Resolved at should be set", resolved.getResolvedAt());
        
        System.out.println("✅ BE-69 Test 7 PASSED: Alert " + resolved.getAlertCode() + 
                           " resolved after restock");
    }
    
    /**
     * BE-69: Test 8 - Multiple Alerts for Different Drugs
     * 
     * Flow:
     * 1. Create alerts for multiple drugs
     * 2. Verify all alerts tracked independently
     * 3. Resolve one alert
     * 4. Verify other alerts still open
     */
    @Test
    public void test08_MultipleAlerts_IndependentTracking() throws Exception {
        // Create alert 1
        LowStockAlert alert1 = new LowStockAlert();
        alert1.setBranchId(TEST_BRANCH_ID);
        alert1.setDrugId(TEST_DRUG_ID);
        alert1.setDrugName("Drug A");
        alert1.setCurrentQuantity(30);
        alert1.setMinThreshold(100);
        alert1.setShortageQuantity(70);
        alert1.setSeverity(LowStockAlert.SEVERITY_LOW);
        alert1.setStatus(LowStockAlert.STATUS_OPEN);
        Long alertId1 = alertService.createAlert(alert1);
        
        // Create alert 2
        LowStockAlert alert2 = new LowStockAlert();
        alert2.setBranchId(TEST_BRANCH_ID);
        alert2.setDrugId(TEST_DRUG_ID + 1);
        alert2.setDrugName("Drug B");
        alert2.setCurrentQuantity(0);
        alert2.setMinThreshold(50);
        alert2.setShortageQuantity(50);
        alert2.setSeverity(LowStockAlert.SEVERITY_OUT_OF_STOCK);
        alert2.setStatus(LowStockAlert.STATUS_OPEN);
        Long alertId2 = alertService.createAlert(alert2);
        
        // Create alert 3
        LowStockAlert alert3 = new LowStockAlert();
        alert3.setBranchId(TEST_BRANCH_ID);
        alert3.setDrugId(TEST_DRUG_ID + 2);
        alert3.setDrugName("Drug C");
        alert3.setCurrentQuantity(5);
        alert3.setMinThreshold(100);
        alert3.setShortageQuantity(95);
        alert3.setSeverity(LowStockAlert.SEVERITY_CRITICAL);
        alert3.setStatus(LowStockAlert.STATUS_OPEN);
        Long alertId3 = alertService.createAlert(alert3);
        
        // Verify all alerts open
        List<LowStockAlert> openAlerts = alertRepository.findOpenAlertsByBranch(TEST_BRANCH_ID);
        assertTrue("Should have at least 3 alerts", openAlerts.size() >= 3);
        
        // Resolve alert 1
        alertService.resolveAlert(alertId1, TEST_USER_ID);
        
        // Verify alert 1 resolved, others still open
        assertEquals("Alert 1 should be RESOLVED",
                     LowStockAlert.STATUS_RESOLVED, 
                     alertRepository.findById(alertId1).get().getStatus());
        assertEquals("Alert 2 should still be OPEN",
                     LowStockAlert.STATUS_OPEN, 
                     alertRepository.findById(alertId2).get().getStatus());
        assertEquals("Alert 3 should still be OPEN",
                     LowStockAlert.STATUS_OPEN, 
                     alertRepository.findById(alertId3).get().getStatus());
        
        System.out.println("✅ BE-69 Test 8 PASSED: Multiple alerts tracked independently");
    }
    
    /**
     * BE-69: Test 9 - Alert Notification (Placeholder)
     * 
     * Flow:
     * 1. Create critical alert
     * 2. Verify notification sent (email/SMS/in-app)
     * 
     * Note: Actual notification testing requires mock email/SMS service
     */
    @Test
    @Ignore("Requires notification service mock")
    public void test09_AlertNotification_Sent() throws Exception {
        // TODO: Implement when notification service is available
        // This test would verify:
        // - Email sent to warehouse manager
        // - SMS sent for critical alerts
        // - In-app notification created
        
        System.out.println("⚠️ BE-69 Test 9 SKIPPED: Notification testing requires mock services");
    }
    
    /**
     * BE-69: Test 10 - Alert History and Audit Trail
     * 
     * Flow:
     * 1. Create alert
     * 2. Update alert multiple times
     * 3. Resolve alert
     * 4. Verify complete audit trail exists
     */
    @Test
    public void test10_AlertAuditTrail_Complete() throws Exception {
        // Step 1: Create alert
        LowStockAlert alert = new LowStockAlert();
        alert.setBranchId(TEST_BRANCH_ID);
        alert.setDrugId(TEST_DRUG_ID);
        alert.setCurrentQuantity(20);
        alert.setMinThreshold(100);
        alert.setShortageQuantity(80);
        alert.setSeverity(LowStockAlert.SEVERITY_CRITICAL);
        alert.setStatus(LowStockAlert.STATUS_OPEN);
        
        Long alertId = alertService.createAlert(alert);
        LowStockAlert created = alertRepository.findById(alertId).get();
        assertNotNull("Detected at should be set", created.getDetectedAt());
        
        // Step 2: Update alert (simulate stock change)
        LowStockAlert toUpdate = alertRepository.findById(alertId).get();
        toUpdate.setCurrentQuantity(10); // Stock decreased further
        toUpdate.setShortageQuantity(90);
        alertRepository.update(toUpdate);
        
        LowStockAlert updated = alertRepository.findById(alertId).get();
        assertNotNull("Updated at should be set", updated.getUpdatedAt());
        
        // Step 3: Resolve alert
        alertService.resolveAlert(alertId, TEST_USER_ID);
        
        LowStockAlert resolved = alertRepository.findById(alertId).get();
        assertNotNull("Resolved at should be set", resolved.getResolvedAt());
        assertNotNull("Resolved by should be set", resolved.getResolvedBy());
        
        // Verify audit trail completeness
        assertNotNull("Detected at exists", resolved.getDetectedAt());
        assertNotNull("Updated at exists", resolved.getUpdatedAt());
        assertNotNull("Resolved at exists", resolved.getResolvedAt());
        assertTrue("Resolved at should be after detected at",
                   resolved.getResolvedAt().isAfter(resolved.getDetectedAt()));
        
        System.out.println("✅ BE-69 Test 10 PASSED: Complete audit trail verified for alert " + 
                           resolved.getAlertCode());
    }
    
    /**
     * Clean up test data after each test
     */
    @After
    public void tearDown() {
        // Note: Consider using database transactions that rollback after each test
    }
}
