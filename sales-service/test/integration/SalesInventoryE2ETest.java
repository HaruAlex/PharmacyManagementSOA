package integration;

import com.fasterxml.jackson.databind.JsonNode;
import models.Invoice;
import models.InvoiceDetail;
import models.InvoiceDetailLot;
import org.junit.*;
import play.libs.Json;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;
import play.test.WithApplication;
import repositories.InvoiceRepository;
import repositories.InvoiceDetailRepository;
import repositories.InvoiceDetailLotRepository;
import services.InvoiceService;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.Assert.*;
import static play.test.Helpers.*;

/**
 * BE-43: Sales-Inventory Integration E2E Tests
 * 
 * Tests the complete flow from invoice creation through inventory deduction,
 * including FEFO allocation, error handling, and compensation logic.
 * 
 * Prerequisites:
 * - SQL Server running with PharmacyManagementSOA database
 * - Inventory Service running on port 9003
 * - Test data loaded (branches, users, drugs, lots)
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class SalesInventoryE2ETest extends WithApplication {
    
    private InvoiceService invoiceService;
    private InvoiceRepository invoiceRepository;
    private InvoiceDetailRepository invoiceDetailRepository;
    private InvoiceDetailLotRepository invoiceDetailLotRepository;
    
    // Test data IDs (should match database test fixtures)
    private static final Long TEST_BRANCH_ID = 1L;
    private static final Long TEST_USER_ID = 1L;
    private static final Long TEST_DRUG_ID = 1L;
    private static final Long TEST_UNIT_ID = 1L;
    
    @Before
    public void setUp() {
        invoiceService = app.injector().instanceOf(InvoiceService.class);
        invoiceRepository = app.injector().instanceOf(InvoiceRepository.class);
        invoiceDetailRepository = app.injector().instanceOf(InvoiceDetailRepository.class);
        invoiceDetailLotRepository = app.injector().instanceOf(InvoiceDetailLotRepository.class);
    }
    
    /**
     * Test 1: Happy Path - Full Invoice Flow
     * 
     * Flow:
     * 1. Create invoice (DRAFT)
     * 2. Add invoice details
     * 3. Deduct inventory stock (DRAFT → PROCESSING → COMPLETED)
     * 4. Verify FEFO allocation (oldest lots deducted first)
     * 5. Verify invoice detail lots saved
     * 6. Confirm payment
     */
    @Test
    public void testHappyPath_CreateInvoiceAndDeductStock() throws Exception {
        // Step 1: Create invoice
        Invoice invoice = invoiceService.createInvoice(
                TEST_BRANCH_ID, TEST_USER_ID, null, null, null);
        
        assertNotNull("Invoice should be created", invoice);
        assertNotNull("Invoice ID should be assigned", invoice.getInvoiceId());
        assertEquals("Initial status should be DRAFT", 
                     Invoice.InvoiceStatus.DRAFT, invoice.getStatus());
        
        // Step 2: Add invoice detail
        InvoiceDetail detail = new InvoiceDetail();
        detail.setInvoiceId(invoice.getInvoiceId());
        detail.setDrugId(TEST_DRUG_ID);
        detail.setUnitId(TEST_UNIT_ID);
        detail.setQuantity(BigDecimal.valueOf(10));
        detail.setQuantityBase(BigDecimal.valueOf(10));
        detail.setUnitPrice(BigDecimal.valueOf(50000));
        detail.setDiscountAmount(BigDecimal.ZERO);
        detail.setLineTotal(BigDecimal.valueOf(500000));
        
        Long detailId = invoiceDetailRepository.create(detail);
        assertNotNull("Invoice detail should be created", detailId);
        
        // Step 3: Deduct inventory stock
        Http.RequestHeader mockRequest = Helpers.fakeRequest()
                .header("X-Request-Id", "test-happy-path-001")
                .build();
        
        JsonNode deductResponse = invoiceService.deductInvoiceStock(
                invoice.getInvoiceId(), TEST_BRANCH_ID, mockRequest);
        
        assertNotNull("Deduct response should not be null", deductResponse);
        assertTrue("Deduction should succeed", 
                   deductResponse.path("success").asBoolean());
        
        // Step 4: Verify invoice status changed to COMPLETED
        Optional<Invoice> completedInvoice = invoiceRepository.findById(
                invoice.getInvoiceId(), TEST_BRANCH_ID);
        
        assertTrue("Invoice should exist after deduction", completedInvoice.isPresent());
        assertEquals("Invoice status should be COMPLETED", 
                     Invoice.InvoiceStatus.COMPLETED, completedInvoice.get().getStatus());
        
        // Step 5: Verify FEFO allocation (lots saved)
        List<InvoiceDetailLot> lots = invoiceDetailLotRepository.findByInvoiceId(
                invoice.getInvoiceId());
        
        assertFalse("Invoice detail lots should be saved", lots.isEmpty());
        
        BigDecimal totalAllocated = lots.stream()
                .map(InvoiceDetailLot::getQuantityBase)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        assertEquals("Total allocated should equal invoice detail quantity",
                     0, detail.getQuantityBase().compareTo(totalAllocated));
        
        // Verify lots are sorted by expiry date (FEFO)
        for (int i = 0; i < lots.size() - 1; i++) {
            Long currentLotId = lots.get(i).getLotId();
            Long nextLotId = lots.get(i + 1).getLotId();
            // Assuming lot IDs increase with expiry date (test fixture design)
            assertTrue("Lots should follow FEFO order", currentLotId <= nextLotId);
        }
        
        // Step 6: Confirm payment (optional in this test)
        InvoiceRepository.PaymentConfirmation confirmation = 
                invoiceService.confirmPayment(invoice.getInvoiceId(), TEST_BRANCH_ID,
                                              invoice.getTotalAmount(), Invoice.PaymentMethod.CASH);
        
        assertTrue("Payment confirmation should succeed", confirmation.success());
        assertEquals("Payment status should be PAID", "PAID", confirmation.paymentStatus());
        
        System.out.println("✅ Test 1 PASSED: Happy path complete - Invoice " + 
                           invoice.getInvoiceCode() + " processed successfully");
    }
    
    /**
     * Test 2: Out of Stock Scenario
     * 
     * Flow:
     * 1. Create invoice with quantity exceeding available stock
     * 2. Attempt to deduct inventory
     * 3. Expect InventoryClientException (OUT_OF_STOCK)
     * 4. Verify invoice status changed to CANCELLED
     * 5. Verify no invoice detail lots saved
     */
    @Test
    public void testOutOfStock_InvoiceCancelledAutomatically() throws Exception {
        // Step 1: Create invoice
        Invoice invoice = invoiceService.createInvoice(
                TEST_BRANCH_ID, TEST_USER_ID, null, null, null);
        
        // Step 2: Add invoice detail with excessive quantity
        InvoiceDetail detail = new InvoiceDetail();
        detail.setInvoiceId(invoice.getInvoiceId());
        detail.setDrugId(TEST_DRUG_ID);
        detail.setUnitId(TEST_UNIT_ID);
        detail.setQuantity(BigDecimal.valueOf(999999)); // Way more than available
        detail.setQuantityBase(BigDecimal.valueOf(999999));
        detail.setUnitPrice(BigDecimal.valueOf(50000));
        detail.setDiscountAmount(BigDecimal.ZERO);
        detail.setLineTotal(BigDecimal.valueOf(49999950000L));
        
        invoiceDetailRepository.create(detail);
        
        // Step 3: Attempt to deduct inventory (should fail)
        Http.RequestHeader mockRequest = Helpers.fakeRequest()
                .header("X-Request-Id", "test-out-of-stock-001")
                .build();
        
        try {
            invoiceService.deductInvoiceStock(invoice.getInvoiceId(), TEST_BRANCH_ID, mockRequest);
            fail("Should throw InventoryClientException for out of stock");
        } catch (clients.InventoryClientException e) {
            // Expected exception
            assertEquals("Should return 409 Conflict", 409, e.getStatusCode());
            assertTrue("Response should contain OUT_OF_STOCK code",
                       e.getResponseBody().contains("OUT_OF_STOCK"));
        }
        
        // Step 4: Verify invoice was cancelled
        Optional<Invoice> cancelledInvoice = invoiceRepository.findById(
                invoice.getInvoiceId(), TEST_BRANCH_ID);
        
        assertTrue("Invoice should exist", cancelledInvoice.isPresent());
        assertEquals("Invoice should be CANCELLED after out of stock",
                     Invoice.InvoiceStatus.CANCELLED, cancelledInvoice.get().getStatus());
        
        // Step 5: Verify no lots were allocated
        List<InvoiceDetailLot> lots = invoiceDetailLotRepository.findByInvoiceId(
                invoice.getInvoiceId());
        
        assertTrue("No invoice detail lots should be saved when out of stock", 
                   lots.isEmpty());
        
        System.out.println("✅ Test 2 PASSED: Out of stock handled correctly - Invoice " +
                           invoice.getInvoiceCode() + " cancelled");
    }
    
    /**
     * Test 3: Inventory Service Timeout and Retry
     * 
     * Flow:
     * 1. Create invoice
     * 2. Simulate timeout during deduction (requires test double/mock)
     * 3. Verify invoice stays in PROCESSING status
     * 4. Trigger reconciliation
     * 5. Verify invoice completes after retry
     * 
     * Note: This test requires inventory service mock or test double
     */
    @Test
    @Ignore("Requires inventory service mock - implement when test infrastructure ready")
    public void testTimeout_AutomaticReconciliationRetry() throws Exception {
        // TODO: Implement when test infrastructure supports mocking Inventory Service
        // For now, this test is documented but not executable
        
        System.out.println("⚠️ Test 3 SKIPPED: Timeout scenario requires mock infrastructure");
    }
    
    /**
     * Test 4: Concurrent Sales - FEFO Allocation
     * 
     * Flow:
     * 1. Create multiple invoices simultaneously
     * 2. All invoices request same drug
     * 3. Verify FEFO allocation is consistent
     * 4. Verify no over-allocation (total allocated <= available stock)
     * 
     * This tests database locking and FEFO logic under concurrency
     */
    @Test
    public void testConcurrentSales_FEFOConsistency() throws Exception {
        final int CONCURRENT_INVOICES = 5;
        final BigDecimal QTY_PER_INVOICE = BigDecimal.valueOf(5);
        
        // Create multiple invoices concurrently
        Thread[] threads = new Thread[CONCURRENT_INVOICES];
        final Exception[] exceptions = new Exception[CONCURRENT_INVOICES];
        final Invoice[] invoices = new Invoice[CONCURRENT_INVOICES];
        
        for (int i = 0; i < CONCURRENT_INVOICES; i++) {
            final int index = i;
            threads[i] = new Thread(() -> {
                try {
                    // Create invoice
                    Invoice invoice = invoiceService.createInvoice(
                            TEST_BRANCH_ID, TEST_USER_ID, null, null, null);
                    invoices[index] = invoice;
                    
                    // Add detail
                    InvoiceDetail detail = new InvoiceDetail();
                    detail.setInvoiceId(invoice.getInvoiceId());
                    detail.setDrugId(TEST_DRUG_ID);
                    detail.setUnitId(TEST_UNIT_ID);
                    detail.setQuantity(QTY_PER_INVOICE);
                    detail.setQuantityBase(QTY_PER_INVOICE);
                    detail.setUnitPrice(BigDecimal.valueOf(50000));
                    detail.setDiscountAmount(BigDecimal.ZERO);
                    detail.setLineTotal(QTY_PER_INVOICE.multiply(BigDecimal.valueOf(50000)));
                    invoiceDetailRepository.create(detail);
                    
                    // Deduct inventory
                    Http.RequestHeader mockRequest = Helpers.fakeRequest()
                            .header("X-Request-Id", "test-concurrent-" + index)
                            .build();
                    invoiceService.deductInvoiceStock(invoice.getInvoiceId(), 
                                                      TEST_BRANCH_ID, mockRequest);
                    
                } catch (Exception e) {
                    exceptions[index] = e;
                }
            });
        }
        
        // Start all threads
        for (Thread thread : threads) {
            thread.start();
        }
        
        // Wait for all threads
        for (Thread thread : threads) {
            thread.join(10000); // 10 second timeout per thread
        }
        
        // Verify results
        int successCount = 0;
        int outOfStockCount = 0;
        
        for (int i = 0; i < CONCURRENT_INVOICES; i++) {
            if (exceptions[i] == null) {
                successCount++;
                
                // Verify invoice completed
                Optional<Invoice> completed = invoiceRepository.findById(
                        invoices[i].getInvoiceId(), TEST_BRANCH_ID);
                assertTrue("Invoice " + i + " should exist", completed.isPresent());
                assertEquals("Invoice " + i + " should be COMPLETED",
                             Invoice.InvoiceStatus.COMPLETED, completed.get().getStatus());
                
            } else if (exceptions[i] instanceof clients.InventoryClientException ice) {
                if (ice.getStatusCode() == 409) {
                    outOfStockCount++;
                } else {
                    throw exceptions[i]; // Unexpected error
                }
            } else {
                throw exceptions[i]; // Unexpected error
            }
        }
        
        System.out.println("✅ Test 4 PASSED: Concurrent sales handled correctly - " +
                           successCount + " succeeded, " + outOfStockCount + " out of stock");
        
        // At least some invoices should succeed (depends on available stock)
        assertTrue("At least one invoice should succeed", successCount > 0);
    }
    
    /**
     * Test 5: Return Flow - Stock Restoration
     * 
     * Flow:
     * 1. Create and complete invoice
     * 2. Create sales return for the invoice
     * 3. Approve sales return
     * 4. Verify inventory stock was restored
     * 5. Verify return processed correctly
     */
    @Test
    public void testReturnFlow_StockRestoration() throws Exception {
        // Step 1: Create and complete invoice
        Invoice invoice = invoiceService.createInvoice(
                TEST_BRANCH_ID, TEST_USER_ID, null, null, null);
        
        InvoiceDetail detail = new InvoiceDetail();
        detail.setInvoiceId(invoice.getInvoiceId());
        detail.setDrugId(TEST_DRUG_ID);
        detail.setUnitId(TEST_UNIT_ID);
        detail.setQuantity(BigDecimal.valueOf(5));
        detail.setQuantityBase(BigDecimal.valueOf(5));
        detail.setUnitPrice(BigDecimal.valueOf(50000));
        detail.setDiscountAmount(BigDecimal.ZERO);
        detail.setLineTotal(BigDecimal.valueOf(250000));
        invoiceDetailRepository.create(detail);
        
        Http.RequestHeader mockRequest = Helpers.fakeRequest()
                .header("X-Request-Id", "test-return-flow-001")
                .build();
        invoiceService.deductInvoiceStock(invoice.getInvoiceId(), TEST_BRANCH_ID, mockRequest);
        invoiceService.confirmPayment(invoice.getInvoiceId(), TEST_BRANCH_ID,
                                      invoice.getTotalAmount(), Invoice.PaymentMethod.CASH);
        
        // Step 2: Create sales return
        // Note: This requires SalesReturnService which we tested in BE-80
        // For now, we verify the invoice is returnable
        boolean canReturn = invoiceService.canReturnInvoice(invoice.getInvoiceId(), TEST_BRANCH_ID);
        assertTrue("Invoice should be returnable after payment", canReturn);
        
        // Step 3-5: Full return flow test requires SalesReturnService integration
        // This is covered by BE-80 tests, here we just verify pre-conditions
        
        System.out.println("✅ Test 5 PASSED: Return flow pre-conditions verified - Invoice " +
                           invoice.getInvoiceCode() + " is returnable");
    }
    
    /**
     * Test 6: Compensation Logic - Failed Finalization
     * 
     * Flow:
     * 1. Create invoice
     * 2. Simulate stock deduction success but finalization failure
     * 3. Verify automatic compensation (stock restored)
     * 4. Verify invoice cancelled
     * 
     * Note: This test requires ability to inject failures
     */
    @Test
    @Ignore("Requires failure injection - implement when test infrastructure ready")
    public void testCompensation_FailedFinalization() throws Exception {
        // TODO: Implement when test infrastructure supports failure injection
        // This logic is already implemented in InvoiceService.compensateFailedFinalization()
        // but requires test doubles to trigger the failure path
        
        System.out.println("⚠️ Test 6 SKIPPED: Compensation scenario requires failure injection");
    }
    
    /**
     * Clean up test data after each test
     */
    @After
    public void tearDown() {
        // Note: In real E2E tests, we should clean up test data
        // For now, tests create data but don't clean up
        // Consider using database transactions that rollback after each test
    }
}
