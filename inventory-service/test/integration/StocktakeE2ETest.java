package integration;

import models.stocktakes.Stocktake;
import models.stocktakes.StocktakeItem;
import models.adjustments.StockAdjustment;
import org.junit.*;
import play.test.WithApplication;
import repositories.stocktakes.StocktakeRepository;
import services.StocktakeService;
import services.StockAdjustmentService;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.Assert.*;

/**
 * BE-32, BE-70: Stocktake E2E Tests
 * 
 * Tests the complete stocktake workflow:
 * - Create stocktake (CRUD)
 * - Add stocktake items
 * - Complete stocktake
 * - Generate adjustment from stocktake
 * - Apply adjustment to inventory
 * 
 * Prerequisites:
 * - SQL Server running with PharmacyManagementSOA database
 * - Test data loaded (branches, users, drugs, lots)
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class StocktakeE2ETest extends WithApplication {
    
    private StocktakeService stocktakeService;
    private StocktakeRepository stocktakeRepository;
    private StockAdjustmentService adjustmentService;
    
    // Test data IDs (should match database test fixtures)
    private static final Long TEST_BRANCH_ID = 1L;
    private static final Long TEST_USER_ID = 1L;
    private static final Long TEST_DRUG_ID = 1L;
    private static final Long TEST_LOT_ID = 1L;
    
    @Before
    public void setUp() {
        stocktakeService = app.injector().instanceOf(StocktakeService.class);
        stocktakeRepository = app.injector().instanceOf(StocktakeRepository.class);
        adjustmentService = app.injector().instanceOf(StockAdjustmentService.class);
    }
    
    /**
     * BE-32: Test 1 - Create Stocktake (CRUD)
     * 
     * Flow:
     * 1. Create new stocktake
     * 2. Verify stocktake created with correct status
     * 3. Verify stocktake code generated
     */
    @Test
    public void test01_CreateStocktake_Success() throws Exception {
        // Step 1: Create stocktake
        Stocktake stocktake = new Stocktake();
        stocktake.setBranchId(TEST_BRANCH_ID);
        stocktake.setNote("Test stocktake for inventory check");
        stocktake.setCreatedBy(TEST_USER_ID);
        
        Long stocktakeId = stocktakeService.createStocktake(stocktake);
        
        // Step 2: Verify creation
        assertNotNull("Stocktake ID should be assigned", stocktakeId);
        
        Optional<Stocktake> created = stocktakeRepository.findById(stocktakeId);
        assertTrue("Stocktake should exist in database", created.isPresent());
        
        Stocktake savedStocktake = created.get();
        assertEquals("Status should be IN_PROGRESS", 
                     Stocktake.STATUS_IN_PROGRESS, savedStocktake.getStatus());
        assertEquals("Branch ID should match", 
                     TEST_BRANCH_ID, savedStocktake.getBranchId());
        
        // Step 3: Verify stocktake code generated
        assertNotNull("Stocktake code should be generated", 
                      savedStocktake.getStocktakeCode());
        assertTrue("Stocktake code should start with KK-", 
                   savedStocktake.getStocktakeCode().startsWith("KK-"));
        
        System.out.println("✅ BE-32 Test 1 PASSED: Stocktake " + 
                           savedStocktake.getStocktakeCode() + " created successfully");
    }
    
    /**
     * BE-32: Test 2 - Read Stocktake (CRUD)
     * 
     * Flow:
     * 1. Create stocktake
     * 2. Read stocktake by ID
     * 3. Verify all fields match
     */
    @Test
    public void test02_ReadStocktake_Success() throws Exception {
        // Step 1: Create stocktake
        Stocktake stocktake = new Stocktake();
        stocktake.setBranchId(TEST_BRANCH_ID);
        stocktake.setNote("Test read stocktake");
        stocktake.setCreatedBy(TEST_USER_ID);
        
        Long stocktakeId = stocktakeService.createStocktake(stocktake);
        
        // Step 2: Read stocktake
        Optional<Stocktake> found = stocktakeRepository.findById(stocktakeId);
        
        // Step 3: Verify
        assertTrue("Stocktake should be found", found.isPresent());
        assertEquals("ID should match", stocktakeId, found.get().getId());
        assertEquals("Note should match", "Test read stocktake", found.get().getNote());
        
        System.out.println("✅ BE-32 Test 2 PASSED: Stocktake read successfully");
    }
    
    /**
     * BE-32: Test 3 - Update Stocktake (CRUD)
     * 
     * Flow:
     * 1. Create stocktake
     * 2. Update stocktake note
     * 3. Verify update persisted
     */
    @Test
    public void test03_UpdateStocktake_Success() throws Exception {
        // Step 1: Create stocktake
        Stocktake stocktake = new Stocktake();
        stocktake.setBranchId(TEST_BRANCH_ID);
        stocktake.setNote("Original note");
        stocktake.setCreatedBy(TEST_USER_ID);
        
        Long stocktakeId = stocktakeService.createStocktake(stocktake);
        
        // Step 2: Update stocktake
        Stocktake toUpdate = stocktakeRepository.findById(stocktakeId).get();
        toUpdate.setNote("Updated note");
        
        stocktakeRepository.update(toUpdate);
        
        // Step 3: Verify update
        Stocktake updated = stocktakeRepository.findById(stocktakeId).get();
        assertEquals("Note should be updated", "Updated note", updated.getNote());
        
        System.out.println("✅ BE-32 Test 3 PASSED: Stocktake updated successfully");
    }
    
    /**
     * BE-32: Test 4 - Delete/Cancel Stocktake (CRUD)
     * 
     * Flow:
     * 1. Create stocktake
     * 2. Cancel stocktake (soft delete)
     * 3. Verify status changed to CANCELLED
     */
    @Test
    public void test04_CancelStocktake_Success() throws Exception {
        // Step 1: Create stocktake
        Stocktake stocktake = new Stocktake();
        stocktake.setBranchId(TEST_BRANCH_ID);
        stocktake.setNote("Test cancel stocktake");
        stocktake.setCreatedBy(TEST_USER_ID);
        
        Long stocktakeId = stocktakeService.createStocktake(stocktake);
        
        // Step 2: Cancel stocktake
        stocktakeService.cancelStocktake(stocktakeId);
        
        // Step 3: Verify cancellation
        Stocktake cancelled = stocktakeRepository.findById(stocktakeId).get();
        assertEquals("Status should be CANCELLED", 
                     Stocktake.STATUS_CANCELLED, cancelled.getStatus());
        
        System.out.println("✅ BE-32 Test 4 PASSED: Stocktake cancelled successfully");
    }
    
    /**
     * BE-70: Test 5 - Stocktake to Adjustment Flow
     * 
     * Flow:
     * 1. Create stocktake
     * 2. Add stocktake items (actual count vs system count)
     * 3. Complete stocktake
     * 4. Generate adjustment from stocktake
     * 5. Verify adjustment created with correct discrepancies
     */
    @Test
    public void test05_StocktakeToAdjustment_HappyPath() throws Exception {
        // Step 1: Create stocktake
        Stocktake stocktake = new Stocktake();
        stocktake.setBranchId(TEST_BRANCH_ID);
        stocktake.setNote("Monthly stocktake November 2026");
        stocktake.setCreatedBy(TEST_USER_ID);
        
        Long stocktakeId = stocktakeService.createStocktake(stocktake);
        
        // Step 2: Add stocktake items with discrepancies
        List<StocktakeItem> items = new ArrayList<>();
        
        StocktakeItem item1 = new StocktakeItem();
        item1.setStocktakeId(stocktakeId);
        item1.setLotId(TEST_LOT_ID);
        item1.setDrugId(TEST_DRUG_ID);
        item1.setSystemQuantityBase(BigDecimal.valueOf(100)); // System shows 100
        item1.setActualQuantityBase(BigDecimal.valueOf(95));  // Actually found 95 (shortage)
        item1.setDiscrepancyQuantityBase(BigDecimal.valueOf(-5)); // -5 discrepancy
        item1.setNote("5 units missing, possibly damaged");
        items.add(item1);
        
        stocktake.setItems(items);
        stocktakeService.updateStocktakeItems(stocktakeId, items);
        
        // Step 3: Complete stocktake
        stocktakeService.completeStocktake(stocktakeId, TEST_USER_ID);
        
        // Verify stocktake completed
        Stocktake completed = stocktakeRepository.findById(stocktakeId).get();
        assertEquals("Status should be COMPLETED", 
                     Stocktake.STATUS_COMPLETED, completed.getStatus());
        assertNotNull("Completed by should be set", completed.getCompletedBy());
        assertNotNull("Completed at should be set", completed.getCompletedAt());
        
        // Step 4: Generate adjustment from stocktake
        StockAdjustment adjustment = adjustmentService.generateFromStocktake(stocktakeId);
        
        // Step 5: Verify adjustment
        assertNotNull("Adjustment should be generated", adjustment);
        assertNotNull("Adjustment ID should be assigned", adjustment.getId());
        assertEquals("Adjustment branch should match stocktake", 
                     TEST_BRANCH_ID, adjustment.getBranchId());
        
        // Verify adjustment items
        assertFalse("Adjustment should have items", adjustment.getItems().isEmpty());
        assertEquals("Should have 1 adjustment item", 1, adjustment.getItems().size());
        
        // Verify adjustment reflects stocktake discrepancy
        assertEquals("Adjustment quantity should be -5", 
                     0, BigDecimal.valueOf(-5).compareTo(
                         adjustment.getItems().get(0).getAdjustmentQuantityBase()));
        
        System.out.println("✅ BE-70 Test 5 PASSED: Stocktake " + completed.getStocktakeCode() + 
                           " completed and adjustment " + adjustment.getAdjustmentCode() + " generated");
    }
    
    /**
     * BE-70: Test 6 - Stocktake with No Discrepancies
     * 
     * Flow:
     * 1. Create stocktake
     * 2. Add items where actual = system (no discrepancy)
     * 3. Complete stocktake
     * 4. Verify no adjustment generated (or empty adjustment)
     */
    @Test
    public void test06_StocktakeNoDiscrepancies_NoAdjustmentNeeded() throws Exception {
        // Step 1: Create stocktake
        Stocktake stocktake = new Stocktake();
        stocktake.setBranchId(TEST_BRANCH_ID);
        stocktake.setNote("Perfect match stocktake");
        stocktake.setCreatedBy(TEST_USER_ID);
        
        Long stocktakeId = stocktakeService.createStocktake(stocktake);
        
        // Step 2: Add items with no discrepancies
        List<StocktakeItem> items = new ArrayList<>();
        
        StocktakeItem item1 = new StocktakeItem();
        item1.setStocktakeId(stocktakeId);
        item1.setLotId(TEST_LOT_ID);
        item1.setDrugId(TEST_DRUG_ID);
        item1.setSystemQuantityBase(BigDecimal.valueOf(100));
        item1.setActualQuantityBase(BigDecimal.valueOf(100)); // Perfect match
        item1.setDiscrepancyQuantityBase(BigDecimal.ZERO);
        item1.setNote("Count matches system perfectly");
        items.add(item1);
        
        stocktake.setItems(items);
        stocktakeService.updateStocktakeItems(stocktakeId, items);
        
        // Step 3: Complete stocktake
        stocktakeService.completeStocktake(stocktakeId, TEST_USER_ID);
        
        // Step 4: Try to generate adjustment
        StockAdjustment adjustment = adjustmentService.generateFromStocktake(stocktakeId);
        
        // Step 5: Verify no adjustment needed (or adjustment has no items)
        if (adjustment != null) {
            assertTrue("Adjustment should have no items or zero adjustments",
                       adjustment.getItems().isEmpty() || 
                       adjustment.getItems().stream().allMatch(
                           item -> item.getAdjustmentQuantityBase().compareTo(BigDecimal.ZERO) == 0
                       ));
        }
        
        System.out.println("✅ BE-70 Test 6 PASSED: Stocktake with no discrepancies handled correctly");
    }
    
    /**
     * BE-70: Test 7 - Multiple Discrepancies in One Stocktake
     * 
     * Flow:
     * 1. Create stocktake
     * 2. Add multiple items with different discrepancies (shortage, overage, match)
     * 3. Complete stocktake
     * 4. Generate adjustment
     * 5. Verify all discrepancies reflected in adjustment
     */
    @Test
    public void test07_StocktakeMultipleDiscrepancies_AllReflectedInAdjustment() throws Exception {
        // Step 1: Create stocktake
        Stocktake stocktake = new Stocktake();
        stocktake.setBranchId(TEST_BRANCH_ID);
        stocktake.setNote("Stocktake with multiple discrepancies");
        stocktake.setCreatedBy(TEST_USER_ID);
        
        Long stocktakeId = stocktakeService.createStocktake(stocktake);
        
        // Step 2: Add multiple items
        List<StocktakeItem> items = new ArrayList<>();
        
        // Item 1: Shortage (-5)
        StocktakeItem item1 = new StocktakeItem();
        item1.setStocktakeId(stocktakeId);
        item1.setLotId(TEST_LOT_ID);
        item1.setDrugId(TEST_DRUG_ID);
        item1.setSystemQuantityBase(BigDecimal.valueOf(100));
        item1.setActualQuantityBase(BigDecimal.valueOf(95));
        item1.setDiscrepancyQuantityBase(BigDecimal.valueOf(-5));
        items.add(item1);
        
        // Item 2: Overage (+3)
        StocktakeItem item2 = new StocktakeItem();
        item2.setStocktakeId(stocktakeId);
        item2.setLotId(TEST_LOT_ID + 1);
        item2.setDrugId(TEST_DRUG_ID + 1);
        item2.setSystemQuantityBase(BigDecimal.valueOf(50));
        item2.setActualQuantityBase(BigDecimal.valueOf(53));
        item2.setDiscrepancyQuantityBase(BigDecimal.valueOf(3));
        items.add(item2);
        
        // Item 3: Perfect match (0)
        StocktakeItem item3 = new StocktakeItem();
        item3.setStocktakeId(stocktakeId);
        item3.setLotId(TEST_LOT_ID + 2);
        item3.setDrugId(TEST_DRUG_ID + 2);
        item3.setSystemQuantityBase(BigDecimal.valueOf(75));
        item3.setActualQuantityBase(BigDecimal.valueOf(75));
        item3.setDiscrepancyQuantityBase(BigDecimal.ZERO);
        items.add(item3);
        
        stocktake.setItems(items);
        stocktakeService.updateStocktakeItems(stocktakeId, items);
        
        // Step 3: Complete stocktake
        stocktakeService.completeStocktake(stocktakeId, TEST_USER_ID);
        
        // Step 4: Generate adjustment
        StockAdjustment adjustment = adjustmentService.generateFromStocktake(stocktakeId);
        
        // Step 5: Verify adjustment
        assertNotNull("Adjustment should be generated", adjustment);
        
        // Should have 2 adjustment items (shortage and overage, excluding perfect match)
        int nonZeroItems = (int) adjustment.getItems().stream()
                .filter(item -> item.getAdjustmentQuantityBase().compareTo(BigDecimal.ZERO) != 0)
                .count();
        
        assertEquals("Should have 2 non-zero adjustment items", 2, nonZeroItems);
        
        System.out.println("✅ BE-70 Test 7 PASSED: Multiple discrepancies handled correctly");
    }
    
    /**
     * Clean up test data after each test
     */
    @After
    public void tearDown() {
        // Note: Consider using database transactions that rollback after each test
        // For now, test data remains in database
    }
}
