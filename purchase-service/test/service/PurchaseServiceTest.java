package service;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.JsonNode;
import exception.PurchaseException;
import org.junit.Test;
import play.libs.Json;
import repository.PurchaseRepository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class PurchaseServiceTest {

    @Test
    public void receiptSearchIncludesEntireEndDate() {
        TestPurchaseRepository repository = new TestPurchaseRepository();
        PurchaseService service = new PurchaseService(repository, new TestPurchaseServiceClient());

        service.searchReceipts("2025-02-10", "2025-02-10", null, null);

        assertEquals(Timestamp.valueOf("2025-02-10 00:00:00"), repository.fromDate);
        assertEquals(Timestamp.valueOf("2025-02-10 23:59:59"), repository.toDate);
    }

    @Test
    public void cancellingReceiptDoesNotValidateExpiryDates() {
        TestPurchaseRepository repository = new TestPurchaseRepository();
        PurchaseRepository.ReceiptRow receipt = new PurchaseRepository.ReceiptRow();
        receipt.id = 7;
        receipt.status = "DRAFT";
        receipt.createdBy = 3;
        repository.receipt = receipt;
        PurchaseService service = new PurchaseService(repository, new TestPurchaseServiceClient());

        service.transitionReceipt(7, Json.newObject().put("status", "CANCELLED"));

        assertTrue(repository.transitioned);
    }

    @Test
    public void approvingReceiptDelegatesStockUpdateToInventoryService() {
        TestPurchaseRepository repository = new TestPurchaseRepository();
        PurchaseRepository.ReceiptRow receipt = new PurchaseRepository.ReceiptRow();
        receipt.id = 7;
        receipt.branchId = 2;
        receipt.createdBy = 3;
        receipt.status = "SUBMITTED";
        repository.receipt = receipt;
        PurchaseRepository.ReceiptDetailRow detail = new PurchaseRepository.ReceiptDetailRow();
        detail.id = 11;
        detail.drugId = 4;
        detail.lotNumber = "LOT-1";
        detail.expiryDate = Date.valueOf(LocalDate.now().plusDays(30));
        detail.quantity = new BigDecimal("5");
        detail.unitCost = new BigDecimal("1.25");
        repository.receiptDetails = Collections.singletonList(detail);
        TestPurchaseServiceClient client = new TestPurchaseServiceClient();
        PurchaseService service = new PurchaseService(repository, client);

        service.transitionReceipt(7, Json.newObject().put("status", "APPROVED"));

        assertTrue(repository.transitioned);
        assertEquals("inventory-service", client.lastServiceName);
        assertEquals("/internal/purchase-receipts/7/receive", client.lastPath);
    }

    @Test
    public void draftReceiptCannotReachInventoryApprovalEndpoint() {
        TestPurchaseRepository repository = new TestPurchaseRepository();
        PurchaseRepository.ReceiptRow receipt = new PurchaseRepository.ReceiptRow();
        receipt.id = 7;
        receipt.createdBy = 3;
        receipt.status = "DRAFT";
        repository.receipt = receipt;
        TestPurchaseServiceClient client = new TestPurchaseServiceClient();
        PurchaseService service = new PurchaseService(repository, client);

        try {
            service.transitionReceipt(7, Json.newObject().put("status", "APPROVED"));
        } catch (PurchaseException e) {
            assertEquals(409, e.getStatus());
            assertEquals(null, client.lastPath);
            return;
        }
        throw new AssertionError("Expected a draft receipt to reject approval");
    }

    @Test
    public void purchaseOrderDetailsCanBeAddedWhileDraft() {
        TestPurchaseRepository repository = new TestPurchaseRepository();
        PurchaseRepository.PurchaseRow order = new PurchaseRepository.PurchaseRow();
        order.id = 5;
        order.status = "DRAFT";
        repository.order = order;
        PurchaseService service = new PurchaseService(repository, new TestPurchaseServiceClient());
        ObjectNode body = Json.newObject().put("drugId", 2).put("quantity", 4).put("expectedUnitCost", 1.25);

        long detailId = service.addPurchaseOrderDetail(5, body);

        assertEquals(11, detailId);
        assertEquals(4, repository.addedQuantity.intValue());
    }

    @Test
    public void purchaseOrderCannotBeApprovedDirectlyFromDraft() {
        TestPurchaseRepository repository = new TestPurchaseRepository();
        PurchaseRepository.PurchaseRow order = new PurchaseRepository.PurchaseRow();
        order.id = 5;
        order.status = "DRAFT";
        repository.order = order;
        PurchaseService service = new PurchaseService(repository, new TestPurchaseServiceClient());

        try {
            service.updatePurchaseOrder(5, Json.newObject().put("status", "APPROVED"));
        } catch (PurchaseException e) {
            assertEquals(409, e.getStatus());
            return;
        }
        throw new AssertionError("Expected invalid purchase order transition to be rejected");
    }

    @Test
    public void purchaseOrderDetailsCannotBeAddedAfterSubmission() {
        TestPurchaseRepository repository = new TestPurchaseRepository();
        PurchaseRepository.PurchaseRow order = new PurchaseRepository.PurchaseRow();
        order.id = 5;
        order.status = "SUBMITTED";
        repository.order = order;
        PurchaseService service = new PurchaseService(repository, new TestPurchaseServiceClient());

        try {
            service.addPurchaseOrderDetail(5, Json.newObject());
        } catch (PurchaseException e) {
            assertEquals(409, e.getStatus());
            return;
        }
        throw new AssertionError("Expected submitted purchase order to reject detail changes");
    }

    @Test
    public void receiptSearchRejectsReversedDateRange() {
        PurchaseService service = new PurchaseService(new TestPurchaseRepository(), new TestPurchaseServiceClient());

        try {
            service.searchReceipts("2025-02-11", "2025-02-10", null, null);
        } catch (PurchaseException e) {
            assertEquals(400, e.getStatus());
            return;
        }
        throw new AssertionError("Expected invalid date range to be rejected");
    }

    private static class TestPurchaseRepository extends PurchaseRepository {
        private Timestamp fromDate;
        private Timestamp toDate;
        private PurchaseRepository.ReceiptRow receipt;
        private PurchaseRepository.PurchaseRow order;
        private java.math.BigDecimal addedQuantity;
        private boolean transitioned;
        private java.util.List<PurchaseRepository.ReceiptDetailRow> receiptDetails;

        private TestPurchaseRepository() {
            super(null);
        }

        @Override
        public java.util.List<PurchaseRepository.ReceiptRow> searchReceipts(
                Timestamp fromDate, Timestamp toDate, Integer supplierId, String status) {
            this.fromDate = fromDate;
            this.toDate = toDate;
            return Collections.emptyList();
        }

        @Override
        public PurchaseRepository.ReceiptRow getReceipt(long id) {
            return receipt;
        }

        @Override
        public java.util.List<PurchaseRepository.ReceiptDetailRow> getReceiptDetails(long receiptId) {
            if (receiptDetails != null) return receiptDetails;
            throw new AssertionError("Expiry validation must not run when cancelling a receipt");
        }

        @Override
        public boolean transitionReceipt(long receiptId, String status, Integer approvedBy) {
            transitioned = true;
            return true;
        }

        @Override
        public boolean beginReceiptApproval(long receiptId) {
            return true;
        }

        @Override
        public boolean finishReceiptApproval(long receiptId, int approvedBy) {
            transitioned = true;
            return true;
        }

        @Override
        public PurchaseRepository.PurchaseRow getPurchaseOrder(long id) {
            return order;
        }

        @Override
        public long addPurchaseOrderDetail(long orderId, PurchaseRepository.OrderDetail detail) throws SQLException {
            addedQuantity = detail.quantity;
            return 11;
        }
    }

    private static class TestPurchaseServiceClient extends PurchaseServiceClient {
        private String lastServiceName;
        private String lastPath;

        @Override
        public boolean exists(String serviceName, String path) {
            return true;
        }

        @Override
        public JsonNode get(String serviceName, String path) {
            return Json.newObject().put("lotId", 1).put("branchId", 1)
                    .put("purchaseReceiptDetailId", 1);
        }

        @Override
        public void post(String serviceName, String path, JsonNode body) {
            lastServiceName = serviceName;
            lastPath = path;
        }
    }
}
