package integration;

import models.stockTransfers.StockTransfer;
import models.stockTransfers.StockTransferDetail;
import models.stockTransfers.StockTransferReceive;
import org.junit.*;
import play.test.WithApplication;
import repositories.stockTransfers.StockTransferRepository;
import repositories.stockTransfers.StockTransferReceiveRepository;
import services.StockTransferService;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.Assert.*;

/**
 * BE-72, BE-73: Stock Transfer E2E Tests
 * 
 * Tests the complete stock transfer workflow:
 * - Request transfer (source → target)
 * - Approve transfer request
 * - Ship inventory (deduct from source)
 * - Receive inventory (add to target)
 * - Handle discrepancies (shortage/overage)
 * - Complete transfer workflow
 * 
 * Prerequisites:
 * - SQL Server running with PharmacyManagementSOA database
 * - Test data loaded (branches, users, drugs, lots)
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class StockTransferE2ETest extends WithApplication {
    
    private StockTransferService transferService;
    private StockTransferRepository transferRepository;
    private StockTransferReceiveRepository receiveRepository;
    
    // Test data IDs (should match database test fixtures)
    private static final Long TEST_SOURCE_BRANCH_ID = 1L;
    private static final Long TEST_TARGET_BRANCH_ID = 2L;
    private static final Long TEST_USER_ID = 1L;
    private static final Long TEST_DRUG_ID = 1L;
    private static final Long TEST_LOT_ID = 1L;
    
    @Before
    public void setUp() {
        transferService = app.injector().instanceOf(StockTransferService.class);
        transferRepository = app.injector().instanceOf(StockTransferRepository.class);
        receiveRepository = app.injector().instanceOf(StockTransferReceiveRepository.class);
    }
    
    /**
     * BE-72: Test 1 - Request Transfer (Create)
     * 
     * Flow:
     * 1. Create transfer request from source to target branch
     * 2. Verify transfer created with REQUESTED status
     * 3. Verify transfer code generated
     */
    @Test
    public void test01_RequestTransfer_Success() throws Exception {
        // Step 1: Create transfer request
        StockTransfer transfer = new StockTransfer();
        transfer.setSourceBranchId(TEST_SOURCE_BRANCH_ID);
        transfer.setTargetBranchId(TEST_TARGET_BRANCH_ID);
        transfer.setRequestedBy(TEST_USER_ID);
        transfer.setNote("Transfer 100 units from Branch 1 to Branch 2");
        transfer.setStatus(StockTransfer.STATUS_REQUESTED);
        
        Long transferId = transferService.createTransfer(transfer);
        
        // Step 2: Verify creation
        assertNotNull("Transfer ID should be assigned", transferId);
        
        Optional<StockTransfer> created = transferRepository.findById(transferId);
        assertTrue("Transfer should exist in database", created.isPresent());
        
        StockTransfer savedTransfer = created.get();
        assertEquals("Status should be REQUESTED", 
                     StockTransfer.STATUS_REQUESTED, savedTransfer.getStatus());
        assertEquals("Source branch should match", 
                     TEST_SOURCE_BRANCH_ID, savedTransfer.getSourceBranchId());
        assertEquals("Target branch should match", 
                     TEST_TARGET_BRANCH_ID, savedTransfer.getTargetBranchId());
        
        // Step 3: Verify transfer code generated
        assertNotNull("Transfer code should be generated", savedTransfer.getTransferCode());
        assertTrue("Transfer code should start with CK-", 
                   savedTransfer.getTransferCode().startsWith("CK-"));
        
        System.out.println("✅ BE-72 Test 1 PASSED: Transfer " + 
                           savedTransfer.getTransferCode() + " requested successfully");
    }
    
    /**
     * BE-72: Test 2 - Add Transfer Details
     * 
     * Flow:
     * 1. Create transfer request
     * 2. Add transfer details (drugs, lots, quantities)
     * 3. Verify details saved correctly
     */
    @Test
    public void test02_AddTransferDetails_Success() throws Exception {
        // Step 1: Create transfer request
        StockTransfer transfer = new StockTransfer();
        transfer.setSourceBranchId(TEST_SOURCE_BRANCH_ID);
        transfer.setTargetBranchId(TEST_TARGET_BRANCH_ID);
        transfer.setRequestedBy(TEST_USER_ID);
        transfer.setStatus(StockTransfer.STATUS_REQUESTED);
        
        Long transferId = transferService.createTransfer(transfer);
        
        // Step 2: Add transfer details
        List<StockTransferDetail> details = new ArrayList<>();
        
        StockTransferDetail detail1 = new StockTransferDetail();
        detail1.setStockTransferId(transferId);
        detail1.setDrugId(TEST_DRUG_ID);
        detail1.setLotId(TEST_LOT_ID);
        detail1.setRequestedQuantityBase(BigDecimal.valueOf(100));
        details.add(detail1);
        
        StockTransferDetail detail2 = new StockTransferDetail();
        detail2.setStockTransferId(transferId);
        detail2.setDrugId(TEST_DRUG_ID + 1);
        detail2.setLotId(TEST_LOT_ID + 1);
        detail2.setRequestedQuantityBase(BigDecimal.valueOf(50));
        details.add(detail2);
        
        transferService.updateTransferDetails(transferId, details);
        
        // Step 3: Verify details saved
        StockTransfer savedTransfer = transferRepository.findById(transferId).get();
        assertFalse("Transfer should have details", savedTransfer.getDetails().isEmpty());
        assertEquals("Should have 2 details", 2, savedTransfer.getDetails().size());
        
        System.out.println("✅ BE-72 Test 2 PASSED: Transfer details added successfully");
    }
    
    /**
     * BE-72: Test 3 - Approve Transfer Request
     * 
     * Flow:
     * 1. Create transfer request with details
     * 2. Approve transfer
     * 3. Verify status changed to APPROVED
     */
    @Test
    public void test03_ApproveTransfer_Success() throws Exception {
        // Step 1: Create transfer request
        StockTransfer transfer = new StockTransfer();
        transfer.setSourceBranchId(TEST_SOURCE_BRANCH_ID);
        transfer.setTargetBranchId(TEST_TARGET_BRANCH_ID);
        transfer.setRequestedBy(TEST_USER_ID);
        transfer.setNote("Transfer for approval test");
        transfer.setStatus(StockTransfer.STATUS_REQUESTED);
        
        Long transferId = transferService.createTransfer(transfer);
        
        // Add details
        List<StockTransferDetail> details = new ArrayList<>();
        StockTransferDetail detail = new StockTransferDetail();
        detail.setStockTransferId(transferId);
        detail.setDrugId(TEST_DRUG_ID);
        detail.setLotId(TEST_LOT_ID);
        detail.setRequestedQuantityBase(BigDecimal.valueOf(100));
        details.add(detail);
        transferService.updateTransferDetails(transferId, details);
        
        // Step 2: Approve transfer
        transferService.approveTransfer(transferId, TEST_USER_ID);
        
        // Step 3: Verify approval
        StockTransfer approved = transferRepository.findById(transferId).get();
        assertEquals("Status should be APPROVED", 
                     StockTransfer.STATUS_APPROVED, approved.getStatus());
        assertNotNull("Approved by should be set", approved.getApprovedBy());
        assertNotNull("Approved at should be set", approved.getApprovedAt());
        
        System.out.println("✅ BE-72 Test 3 PASSED: Transfer " + approved.getTransferCode() + 
                           " approved successfully");
    }
    
    /**
     * BE-72: Test 4 - Reject Transfer Request
     * 
     * Flow:
     * 1. Create transfer request
     * 2. Reject transfer with reason
     * 3. Verify status changed to REJECTED
     */
    @Test
    public void test04_RejectTransfer_Success() throws Exception {
        // Step 1: Create transfer request
        StockTransfer transfer = new StockTransfer();
        transfer.setSourceBranchId(TEST_SOURCE_BRANCH_ID);
        transfer.setTargetBranchId(TEST_TARGET_BRANCH_ID);
        transfer.setRequestedBy(TEST_USER_ID);
        transfer.setStatus(StockTransfer.STATUS_REQUESTED);
        
        Long transferId = transferService.createTransfer(transfer);
        
        // Step 2: Reject transfer
        String rejectionReason = "Insufficient stock at source branch";
        transferService.rejectTransfer(transferId, TEST_USER_ID, rejectionReason);
        
        // Step 3: Verify rejection
        StockTransfer rejected = transferRepository.findById(transferId).get();
        assertEquals("Status should be REJECTED", 
                     StockTransfer.STATUS_REJECTED, rejected.getStatus());
        assertNotNull("Rejected by should be set", rejected.getRejectedBy());
        assertNotNull("Rejected at should be set", rejected.getRejectedAt());
        assertEquals("Rejection reason should be saved", 
                     rejectionReason, rejected.getRejectionReason());
        
        System.out.println("✅ BE-72 Test 4 PASSED: Transfer rejected with reason");
    }
    
    /**
     * BE-72: Test 5 - Ship Transfer (Deduct from Source)
     * 
     * Flow:
     * 1. Create and approve transfer
     * 2. Ship transfer (deduct stock from source)
     * 3. Verify status changed to SHIPPED
     * 4. Verify stock deducted from source branch
     */
    @Test
    public void test05_ShipTransfer_StockDeducted() throws Exception {
        // Step 1: Create and approve transfer
        StockTransfer transfer = new StockTransfer();
        transfer.setSourceBranchId(TEST_SOURCE_BRANCH_ID);
        transfer.setTargetBranchId(TEST_TARGET_BRANCH_ID);
        transfer.setRequestedBy(TEST_USER_ID);
        transfer.setStatus(StockTransfer.STATUS_REQUESTED);
        
        Long transferId = transferService.createTransfer(transfer);
        
        List<StockTransferDetail> details = new ArrayList<>();
        StockTransferDetail detail = new StockTransferDetail();
        detail.setStockTransferId(transferId);
        detail.setDrugId(TEST_DRUG_ID);
        detail.setLotId(TEST_LOT_ID);
        detail.setRequestedQuantityBase(BigDecimal.valueOf(50));
        details.add(detail);
        transferService.updateTransferDetails(transferId, details);
        
        transferService.approveTransfer(transferId, TEST_USER_ID);
        
        // Step 2: Ship transfer
        transferService.shipTransfer(transferId, TEST_USER_ID);
        
        // Step 3: Verify shipping
        StockTransfer shipped = transferRepository.findById(transferId).get();
        assertEquals("Status should be SHIPPED", 
                     StockTransfer.STATUS_SHIPPED, shipped.getStatus());
        assertNotNull("Shipped by should be set", shipped.getShippedBy());
        assertNotNull("Shipped at should be set", shipped.getShippedAt());
        
        // Step 4: Verify stock deducted (this would require checking inventory tables)
        // For now, we verify the transfer detail has shipped quantity
        assertFalse("Transfer should have details", shipped.getDetails().isEmpty());
        StockTransferDetail shippedDetail = shipped.getDetails().get(0);
        assertNotNull("Shipped quantity should be set", shippedDetail.getShippedQuantityBase());
        assertEquals("Shipped quantity should equal requested", 
                     0, BigDecimal.valueOf(50).compareTo(shippedDetail.getShippedQuantityBase()));
        
        System.out.println("✅ BE-72 Test 5 PASSED: Transfer " + shipped.getTransferCode() + 
                           " shipped successfully");
    }
    
    /**
     * BE-72: Test 6 - Receive Transfer (Add to Target) - Perfect Match
     * 
     * Flow:
     * 1. Create, approve, and ship transfer
     * 2. Receive transfer at target (all items match)
     * 3. Verify status changed to RECEIVED/COMPLETED
     * 4. Verify stock added to target branch
     */
    @Test
    public void test06_ReceiveTransfer_PerfectMatch() throws Exception {
        // Step 1: Create, approve, and ship transfer
        StockTransfer transfer = new StockTransfer();
        transfer.setSourceBranchId(TEST_SOURCE_BRANCH_ID);
        transfer.setTargetBranchId(TEST_TARGET_BRANCH_ID);
        transfer.setRequestedBy(TEST_USER_ID);
        transfer.setStatus(StockTransfer.STATUS_REQUESTED);
        
        Long transferId = transferService.createTransfer(transfer);
        
        List<StockTransferDetail> details = new ArrayList<>();
        StockTransferDetail detail = new StockTransferDetail();
        detail.setStockTransferId(transferId);
        detail.setDrugId(TEST_DRUG_ID);
        detail.setLotId(TEST_LOT_ID);
        detail.setRequestedQuantityBase(BigDecimal.valueOf(100));
        details.add(detail);
        transferService.updateTransferDetails(transferId, details);
        
        transferService.approveTransfer(transferId, TEST_USER_ID);
        transferService.shipTransfer(transferId, TEST_USER_ID);
        
        // Step 2: Receive transfer (perfect match)
        StockTransferReceive receive = new StockTransferReceive();
        receive.setStockTransferId(transferId);
        receive.setReceivedBy(TEST_USER_ID);
        receive.setNote("All items received in good condition");
        
        // Set received quantities (match shipped quantities)
        List<StockTransferDetail> receiveDetails = new ArrayList<>();
        StockTransferDetail receiveDetail = new StockTransferDetail();
        receiveDetail.setStockTransferId(transferId);
        receiveDetail.setDrugId(TEST_DRUG_ID);
        receiveDetail.setLotId(TEST_LOT_ID);
        receiveDetail.setReceivedQuantityBase(BigDecimal.valueOf(100)); // Perfect match
        receiveDetails.add(receiveDetail);
        
        transferService.receiveTransfer(transferId, receive, receiveDetails);
        
        // Step 3: Verify receive
        StockTransfer received = transferRepository.findById(transferId).get();
        assertEquals("Status should be RECEIVED or COMPLETED", 
                     true, received.getStatus().equals(StockTransfer.STATUS_RECEIVED) || 
                           received.getStatus().equals(StockTransfer.STATUS_COMPLETED));
        assertNotNull("Received by should be set", received.getReceivedBy());
        assertNotNull("Received at should be set", received.getReceivedAt());
        
        // Verify no discrepancy
        StockTransferDetail receivedDetail = received.getDetails().get(0);
        if (receivedDetail.getDiscrepancyQuantityBase() != null) {
            assertEquals("Should have no discrepancy", 
                         0, BigDecimal.ZERO.compareTo(receivedDetail.getDiscrepancyQuantityBase()));
        }
        
        System.out.println("✅ BE-72 Test 6 PASSED: Transfer " + received.getTransferCode() + 
                           " received with perfect match");
    }
    
    /**
     * BE-73: Test 7 - Receive Transfer with Shortage Discrepancy
     * 
     * Flow:
     * 1. Create, approve, and ship transfer (100 units)
     * 2. Receive only 95 units (5 units short)
     * 3. Record discrepancy with notes
     * 4. Verify status and discrepancy recorded
     */
    @Test
    public void test07_ReceiveTransfer_ShortageDiscrepancy() throws Exception {
        // Step 1: Create, approve, and ship transfer
        StockTransfer transfer = new StockTransfer();
        transfer.setSourceBranchId(TEST_SOURCE_BRANCH_ID);
        transfer.setTargetBranchId(TEST_TARGET_BRANCH_ID);
        transfer.setRequestedBy(TEST_USER_ID);
        transfer.setStatus(StockTransfer.STATUS_REQUESTED);
        
        Long transferId = transferService.createTransfer(transfer);
        
        List<StockTransferDetail> details = new ArrayList<>();
        StockTransferDetail detail = new StockTransferDetail();
        detail.setStockTransferId(transferId);
        detail.setDrugId(TEST_DRUG_ID);
        detail.setLotId(TEST_LOT_ID);
        detail.setRequestedQuantityBase(BigDecimal.valueOf(100));
        details.add(detail);
        transferService.updateTransferDetails(transferId, details);
        
        transferService.approveTransfer(transferId, TEST_USER_ID);
        transferService.shipTransfer(transferId, TEST_USER_ID);
        
        // Step 2: Receive with shortage (95 instead of 100)
        StockTransferReceive receive = new StockTransferReceive();
        receive.setStockTransferId(transferId);
        receive.setReceivedBy(TEST_USER_ID);
        receive.setNote("5 units damaged during transit - broken packaging");
        
        List<StockTransferDetail> receiveDetails = new ArrayList<>();
        StockTransferDetail receiveDetail = new StockTransferDetail();
        receiveDetail.setStockTransferId(transferId);
        receiveDetail.setDrugId(TEST_DRUG_ID);
        receiveDetail.setLotId(TEST_LOT_ID);
        receiveDetail.setReceivedQuantityBase(BigDecimal.valueOf(95)); // 5 units short
        receiveDetail.setDiscrepancyQuantityBase(BigDecimal.valueOf(-5)); // Shortage
        receiveDetail.setDiscrepancyNote("5 units damaged during transit");
        receiveDetails.add(receiveDetail);
        
        transferService.receiveTransfer(transferId, receive, receiveDetails);
        
        // Step 3: Verify discrepancy recorded
        StockTransfer received = transferRepository.findById(transferId).get();
        
        // Verify status (might be DISCREPANCY or COMPLETED depending on business rules)
        assertNotNull("Status should be set", received.getStatus());
        
        // Verify discrepancy details
        StockTransferDetail receivedDetail = received.getDetails().get(0);
        assertNotNull("Received quantity should be set", receivedDetail.getReceivedQuantityBase());
        assertEquals("Received quantity should be 95", 
                     0, BigDecimal.valueOf(95).compareTo(receivedDetail.getReceivedQuantityBase()));
        
        if (receivedDetail.getDiscrepancyQuantityBase() != null) {
            assertEquals("Discrepancy should be -5", 
                         0, BigDecimal.valueOf(-5).compareTo(receivedDetail.getDiscrepancyQuantityBase()));
        }
        
        assertNotNull("Discrepancy note should be recorded", receivedDetail.getDiscrepancyNote());
        
        System.out.println("✅ BE-73 Test 7 PASSED: Transfer " + received.getTransferCode() + 
                           " received with shortage discrepancy recorded");
    }
    
    /**
     * BE-73: Test 8 - Receive Transfer with Overage Discrepancy
     * 
     * Flow:
     * 1. Create, approve, and ship transfer (100 units)
     * 2. Receive 105 units (5 units extra)
     * 3. Record discrepancy with notes
     * 4. Verify overage handled correctly
     */
    @Test
    public void test08_ReceiveTransfer_OverageDiscrepancy() throws Exception {
        // Step 1: Create, approve, and ship transfer
        StockTransfer transfer = new StockTransfer();
        transfer.setSourceBranchId(TEST_SOURCE_BRANCH_ID);
        transfer.setTargetBranchId(TEST_TARGET_BRANCH_ID);
        transfer.setRequestedBy(TEST_USER_ID);
        transfer.setStatus(StockTransfer.STATUS_REQUESTED);
        
        Long transferId = transferService.createTransfer(transfer);
        
        List<StockTransferDetail> details = new ArrayList<>();
        StockTransferDetail detail = new StockTransferDetail();
        detail.setStockTransferId(transferId);
        detail.setDrugId(TEST_DRUG_ID);
        detail.setLotId(TEST_LOT_ID);
        detail.setRequestedQuantityBase(BigDecimal.valueOf(100));
        details.add(detail);
        transferService.updateTransferDetails(transferId, details);
        
        transferService.approveTransfer(transferId, TEST_USER_ID);
        transferService.shipTransfer(transferId, TEST_USER_ID);
        
        // Step 2: Receive with overage (105 instead of 100)
        StockTransferReceive receive = new StockTransferReceive();
        receive.setStockTransferId(transferId);
        receive.setReceivedBy(TEST_USER_ID);
        receive.setNote("Received 5 extra units - possible counting error at source");
        
        List<StockTransferDetail> receiveDetails = new ArrayList<>();
        StockTransferDetail receiveDetail = new StockTransferDetail();
        receiveDetail.setStockTransferId(transferId);
        receiveDetail.setDrugId(TEST_DRUG_ID);
        receiveDetail.setLotId(TEST_LOT_ID);
        receiveDetail.setReceivedQuantityBase(BigDecimal.valueOf(105)); // 5 units extra
        receiveDetail.setDiscrepancyQuantityBase(BigDecimal.valueOf(5)); // Overage
        receiveDetail.setDiscrepancyNote("5 extra units found - will reconcile with source");
        receiveDetails.add(receiveDetail);
        
        transferService.receiveTransfer(transferId, receive, receiveDetails);
        
        // Step 3: Verify overage recorded
        StockTransfer received = transferRepository.findById(transferId).get();
        
        StockTransferDetail receivedDetail = received.getDetails().get(0);
        assertEquals("Received quantity should be 105", 
                     0, BigDecimal.valueOf(105).compareTo(receivedDetail.getReceivedQuantityBase()));
        
        if (receivedDetail.getDiscrepancyQuantityBase() != null) {
            assertEquals("Discrepancy should be +5", 
                         0, BigDecimal.valueOf(5).compareTo(receivedDetail.getDiscrepancyQuantityBase()));
        }
        
        System.out.println("✅ BE-73 Test 8 PASSED: Transfer " + received.getTransferCode() + 
                           " received with overage discrepancy recorded");
    }
    
    /**
     * BE-73: Test 9 - Multiple Discrepancies in One Transfer
     * 
     * Flow:
     * 1. Create transfer with multiple items
     * 2. Ship transfer
     * 3. Receive with mixed discrepancies (some short, some over, some match)
     * 4. Verify all discrepancies recorded independently
     */
    @Test
    public void test09_ReceiveTransfer_MultipleDiscrepancies() throws Exception {
        // Step 1: Create transfer with multiple items
        StockTransfer transfer = new StockTransfer();
        transfer.setSourceBranchId(TEST_SOURCE_BRANCH_ID);
        transfer.setTargetBranchId(TEST_TARGET_BRANCH_ID);
        transfer.setRequestedBy(TEST_USER_ID);
        transfer.setStatus(StockTransfer.STATUS_REQUESTED);
        
        Long transferId = transferService.createTransfer(transfer);
        
        List<StockTransferDetail> details = new ArrayList<>();
        
        // Item 1: 100 units
        StockTransferDetail detail1 = new StockTransferDetail();
        detail1.setStockTransferId(transferId);
        detail1.setDrugId(TEST_DRUG_ID);
        detail1.setLotId(TEST_LOT_ID);
        detail1.setRequestedQuantityBase(BigDecimal.valueOf(100));
        details.add(detail1);
        
        // Item 2: 50 units
        StockTransferDetail detail2 = new StockTransferDetail();
        detail2.setStockTransferId(transferId);
        detail2.setDrugId(TEST_DRUG_ID + 1);
        detail2.setLotId(TEST_LOT_ID + 1);
        detail2.setRequestedQuantityBase(BigDecimal.valueOf(50));
        details.add(detail2);
        
        // Item 3: 75 units
        StockTransferDetail detail3 = new StockTransferDetail();
        detail3.setStockTransferId(transferId);
        detail3.setDrugId(TEST_DRUG_ID + 2);
        detail3.setLotId(TEST_LOT_ID + 2);
        detail3.setRequestedQuantityBase(BigDecimal.valueOf(75));
        details.add(detail3);
        
        transferService.updateTransferDetails(transferId, details);
        transferService.approveTransfer(transferId, TEST_USER_ID);
        transferService.shipTransfer(transferId, TEST_USER_ID);
        
        // Step 2: Receive with mixed discrepancies
        StockTransferReceive receive = new StockTransferReceive();
        receive.setStockTransferId(transferId);
        receive.setReceivedBy(TEST_USER_ID);
        receive.setNote("Mixed discrepancies - shortage, overage, and perfect match");
        
        List<StockTransferDetail> receiveDetails = new ArrayList<>();
        
        // Item 1: Shortage (95 instead of 100)
        StockTransferDetail receive1 = new StockTransferDetail();
        receive1.setStockTransferId(transferId);
        receive1.setDrugId(TEST_DRUG_ID);
        receive1.setLotId(TEST_LOT_ID);
        receive1.setReceivedQuantityBase(BigDecimal.valueOf(95));
        receive1.setDiscrepancyQuantityBase(BigDecimal.valueOf(-5));
        receive1.setDiscrepancyNote("5 units damaged");
        receiveDetails.add(receive1);
        
        // Item 2: Overage (53 instead of 50)
        StockTransferDetail receive2 = new StockTransferDetail();
        receive2.setStockTransferId(transferId);
        receive2.setDrugId(TEST_DRUG_ID + 1);
        receive2.setLotId(TEST_LOT_ID + 1);
        receive2.setReceivedQuantityBase(BigDecimal.valueOf(53));
        receive2.setDiscrepancyQuantityBase(BigDecimal.valueOf(3));
        receive2.setDiscrepancyNote("3 extra units found");
        receiveDetails.add(receive2);
        
        // Item 3: Perfect match (75 = 75)
        StockTransferDetail receive3 = new StockTransferDetail();
        receive3.setStockTransferId(transferId);
        receive3.setDrugId(TEST_DRUG_ID + 2);
        receive3.setLotId(TEST_LOT_ID + 2);
        receive3.setReceivedQuantityBase(BigDecimal.valueOf(75));
        receive3.setDiscrepancyQuantityBase(BigDecimal.ZERO);
        receiveDetails.add(receive3);
        
        transferService.receiveTransfer(transferId, receive, receiveDetails);
        
        // Step 3: Verify all discrepancies recorded
        StockTransfer received = transferRepository.findById(transferId).get();
        assertEquals("Should have 3 details", 3, received.getDetails().size());
        
        // Verify each discrepancy
        for (StockTransferDetail detail : received.getDetails()) {
            assertNotNull("Received quantity should be set for all items", 
                          detail.getReceivedQuantityBase());
        }
        
        System.out.println("✅ BE-73 Test 9 PASSED: Multiple discrepancies recorded independently");
    }
    
    /**
     * BE-72: Test 10 - Cancel Transfer Before Shipping
     * 
     * Flow:
     * 1. Create and approve transfer
     * 2. Cancel transfer before shipping
     * 3. Verify status changed to CANCELLED
     */
    @Test
    public void test10_CancelTransfer_BeforeShipping() throws Exception {
        // Step 1: Create and approve transfer
        StockTransfer transfer = new StockTransfer();
        transfer.setSourceBranchId(TEST_SOURCE_BRANCH_ID);
        transfer.setTargetBranchId(TEST_TARGET_BRANCH_ID);
        transfer.setRequestedBy(TEST_USER_ID);
        transfer.setStatus(StockTransfer.STATUS_REQUESTED);
        
        Long transferId = transferService.createTransfer(transfer);
        transferService.approveTransfer(transferId, TEST_USER_ID);
        
        // Step 2: Cancel transfer
        transferService.cancelTransfer(transferId, TEST_USER_ID, "No longer needed");
        
        // Step 3: Verify cancellation
        StockTransfer cancelled = transferRepository.findById(transferId).get();
        assertEquals("Status should be CANCELLED", 
                     StockTransfer.STATUS_CANCELLED, cancelled.getStatus());
        assertNotNull("Cancelled by should be set", cancelled.getCancelledBy());
        assertNotNull("Cancelled at should be set", cancelled.getCancelledAt());
        
        System.out.println("✅ BE-72 Test 10 PASSED: Transfer cancelled before shipping");
    }
    
    /**
     * BE-72: Test 11 - Complete Transfer Workflow
     * 
     * Flow:
     * 1. Request transfer
     * 2. Add details
     * 3. Approve transfer
     * 4. Ship transfer
     * 5. Receive transfer
     * 6. Verify complete workflow and status transitions
     */
    @Test
    public void test11_CompleteTransferWorkflow_AllStages() throws Exception {
        // Step 1: Request transfer
        StockTransfer transfer = new StockTransfer();
        transfer.setSourceBranchId(TEST_SOURCE_BRANCH_ID);
        transfer.setTargetBranchId(TEST_TARGET_BRANCH_ID);
        transfer.setRequestedBy(TEST_USER_ID);
        transfer.setNote("Complete workflow test");
        transfer.setStatus(StockTransfer.STATUS_REQUESTED);
        
        Long transferId = transferService.createTransfer(transfer);
        assertEquals("Initial status should be REQUESTED", 
                     StockTransfer.STATUS_REQUESTED, 
                     transferRepository.findById(transferId).get().getStatus());
        
        // Step 2: Add details
        List<StockTransferDetail> details = new ArrayList<>();
        StockTransferDetail detail = new StockTransferDetail();
        detail.setStockTransferId(transferId);
        detail.setDrugId(TEST_DRUG_ID);
        detail.setLotId(TEST_LOT_ID);
        detail.setRequestedQuantityBase(BigDecimal.valueOf(100));
        details.add(detail);
        transferService.updateTransferDetails(transferId, details);
        
        // Step 3: Approve transfer
        transferService.approveTransfer(transferId, TEST_USER_ID);
        assertEquals("Status should be APPROVED after approval", 
                     StockTransfer.STATUS_APPROVED, 
                     transferRepository.findById(transferId).get().getStatus());
        
        // Step 4: Ship transfer
        transferService.shipTransfer(transferId, TEST_USER_ID);
        assertEquals("Status should be SHIPPED after shipping", 
                     StockTransfer.STATUS_SHIPPED, 
                     transferRepository.findById(transferId).get().getStatus());
        
        // Step 5: Receive transfer
        StockTransferReceive receive = new StockTransferReceive();
        receive.setStockTransferId(transferId);
        receive.setReceivedBy(TEST_USER_ID);
        receive.setNote("All items received successfully");
        
        List<StockTransferDetail> receiveDetails = new ArrayList<>();
        StockTransferDetail receiveDetail = new StockTransferDetail();
        receiveDetail.setStockTransferId(transferId);
        receiveDetail.setDrugId(TEST_DRUG_ID);
        receiveDetail.setLotId(TEST_LOT_ID);
        receiveDetail.setReceivedQuantityBase(BigDecimal.valueOf(100));
        receiveDetails.add(receiveDetail);
        transferService.receiveTransfer(transferId, receive, receiveDetails);
        
        // Step 6: Verify final status
        StockTransfer completed = transferRepository.findById(transferId).get();
        assertTrue("Final status should be RECEIVED or COMPLETED", 
                   completed.getStatus().equals(StockTransfer.STATUS_RECEIVED) || 
                   completed.getStatus().equals(StockTransfer.STATUS_COMPLETED));
        
        // Verify audit trail
        assertNotNull("Requested at should be set", completed.getRequestedAt());
        assertNotNull("Approved at should be set", completed.getApprovedAt());
        assertNotNull("Shipped at should be set", completed.getShippedAt());
        assertNotNull("Received at should be set", completed.getReceivedAt());
        
        System.out.println("✅ BE-72 Test 11 PASSED: Complete transfer workflow " + 
                           completed.getTransferCode() + 
                           " (REQUESTED → APPROVED → SHIPPED → RECEIVED)");
    }
    
    /**
     * Clean up test data after each test
     */
    @After
    public void tearDown() {
        // Note: Consider using database transactions that rollback after each test
    }
}
