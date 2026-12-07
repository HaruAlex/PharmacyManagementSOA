package controllers;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import integration.audit.AuditLogClient;
import play.libs.Json;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;
import security.JwtIdentity;
import services.InvoiceService;
import services.InvoicePdfService;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class SalesBranchControllerTest {
    private InvoiceService invoiceService;
    private InvoicePdfService invoicePdfService;
    private AuditLogClient auditLogClient;
    private SalesInvoiceController controller;

    @BeforeEach
    void setUp() {
        invoiceService = mock(InvoiceService.class);
        invoicePdfService = mock(InvoicePdfService.class);
        auditLogClient = mock(AuditLogClient.class);
        controller = new SalesInvoiceController(invoiceService, auditLogClient, invoicePdfService);
    }

    @Test
    void createInvoiceRejectsBodyBranchOverride() {
        Http.Request request = authenticated(
                Helpers.fakeRequest("POST", "/api/v1/sales/invoices")
                        .header("X-Branch-Id", "2")
                        .bodyJson(Json.parse("{\"branchId\":3,\"userId\":7}")),
                "SP", 7, List.of(2));

        Result result = controller.createInvoice(request);

        assertEquals(Http.Status.FORBIDDEN, result.status());
        assertTrue(Helpers.contentAsString(result).contains("BRANCH_FORBIDDEN"));
        verifyNoInteractions(invoiceService);
    }

    // BE-78: hoa don nhap phai duoc tim theo nhan vien va chi nhanh hien hanh.
    @Test
    void draftInvoicesAreScopedToUserAndBranch() {
        when(invoiceService.getDraftInvoices(7L, 2L)).thenReturn(List.of());
        Http.Request request = authenticated(
                Helpers.fakeRequest("GET", "/api/v1/sales/invoices/drafts")
                        .header("X-Branch-Id", "2"),
                "SP", 7, List.of(2));

        Result result = controller.getDraftInvoices(request);

        assertEquals(Http.Status.OK, result.status());
        verify(invoiceService).getDraftInvoices(7L, 2L);
    }

    // BE-83: chi ap dung khuyen mai tren hoa don DRAFT va tra ve hoa don da cap nhat.
    @Test
    void promotionCanBeAppliedToDraftInvoice() {
        models.Invoice invoice = new models.Invoice();
        invoice.setInvoiceId(41L);
        invoice.setInvoiceCode("CN2-20261204-001");
        invoice.setBranchId(2L);
        invoice.setUserId(7L);
        invoice.setInvoiceDate(java.time.LocalDateTime.of(2026, 12, 4, 10, 0));
        invoice.setSubtotal(java.math.BigDecimal.valueOf(100000));
        invoice.setDiscountAmount(java.math.BigDecimal.ZERO);
        invoice.setTotalAmount(java.math.BigDecimal.valueOf(100000));
        invoice.setStatus(models.Invoice.InvoiceStatus.DRAFT);
        when(invoiceService.applyPromotion(41L, 2L, "TET10")).thenReturn(invoice);
        Http.Request request = authenticated(
                Helpers.fakeRequest("POST", "/api/v1/sales/invoices/41/promotion")
                        .header("X-Branch-Id", "2")
                        .bodyJson(Json.parse("{\"promotionCode\":\"TET10\"}")),
                "SP", 7, List.of(2));

        Result result = controller.applyPromotion(request, 41L);

        assertEquals(Http.Status.OK, result.status());
        verify(invoiceService).applyPromotion(41L, 2L, "TET10");
    }

    // BE-79: khong cho xuat PDF khi hoa don chua COMPLETED.
    @Test
    void invoicePdfIsRejectedWhenInvoiceIsNotCompleted() {
        models.Invoice draft = new models.Invoice();
        draft.setInvoiceId(41L);
        draft.setBranchId(2L);
        draft.setStatus(models.Invoice.InvoiceStatus.DRAFT);
        when(invoiceService.getInvoiceById(41L, 2L)).thenReturn(Optional.of(draft));
        Http.Request request = authenticated(
                Helpers.fakeRequest("GET", "/api/v1/sales/invoices/41/pdf")
                        .header("X-Branch-Id", "2"),
                "SP", 7, List.of(2));

        Result result = controller.getInvoicePdf(request, 41L);

        assertEquals(409, result.status());
        verifyNoInteractions(invoicePdfService);
    }

    @Test
    void invoiceIdLookupPassesSelectedBranchToService() {
        when(invoiceService.getInvoiceById(41L, 2L)).thenReturn(Optional.empty());
        Http.Request request = authenticated(
                Helpers.fakeRequest("GET", "/api/v1/sales/invoices/41")
                        .header("X-Branch-Id", "2"),
                "SP", 7, List.of(2));

        Result result = controller.getInvoiceById(request, 41L);

        assertEquals(Http.Status.NOT_FOUND, result.status());
        verify(invoiceService).getInvoiceById(41L, 2L);
    }

    @Test
    void adminLookupWithoutSelectedBranchUsesChainWideScope() {
        when(invoiceService.getInvoiceById(41L, null)).thenReturn(Optional.empty());
        Http.Request request = authenticated(
                Helpers.fakeRequest("GET", "/api/v1/sales/invoices/41"),
                "AD", 7, List.of(2));

        Result result = controller.getInvoiceById(request, 41L);

        assertEquals(Http.Status.NOT_FOUND, result.status());
        verify(invoiceService).getInvoiceById(41L, null);
    }

    @Test
    void invoiceCompletionRejectsUnknownPaymentMethod() {
        Http.Request request = authenticated(
                Helpers.fakeRequest("POST", "/api/v1/sales/invoices/41/complete")
                        .header("X-Branch-Id", "2")
                        .bodyJson(Json.parse("{\"paymentMethod\":\"CRYPTO\"}")),
                "SP", 7, List.of(2));

        Result result = controller.completeInvoice(request, 41L).toCompletableFuture().join();

        assertEquals(Http.Status.BAD_REQUEST, result.status());
        verifyNoInteractions(invoiceService);
    }

    // BE-82: payment receipt has its own confirmed state and forwards the net amount and method.
    @Test
    void paymentConfirmationRequiresRoleAndReturnsPersistedConfirmation() {
        java.math.BigDecimal amountPaid = new java.math.BigDecimal("25999.00");
        when(invoiceService.confirmPayment(eq(41L), eq(2L), eq(amountPaid),
                eq(models.Invoice.PaymentMethod.CASH)))
                .thenReturn(new repositories.InvoiceRepository.PaymentConfirmation(
                        41L, amountPaid, models.Invoice.PaymentMethod.CASH, false));
        Http.Request request = authenticated(
                Helpers.fakeRequest("POST", "/api/v1/sales/invoices/41/payment")
                        .header("X-Branch-Id", "2")
                        .bodyJson(Json.parse("{\"amountPaid\":25999,\"paymentMethod\":\"cash\"}")),
                "SP", 7, List.of(2));

        Result result = controller.confirmPayment(request, 41L);

        assertEquals(Http.Status.OK, result.status());
        assertEquals("PAID", Json.parse(Helpers.contentAsString(result)).get("paymentStatus").asText());
        verify(invoiceService).confirmPayment(41L, 2L, new java.math.BigDecimal("25999.00"),
                models.Invoice.PaymentMethod.CASH);
    }

    @Test
    void paymentConfirmationRejectsExcessDecimalPlacesBeforeCallingService() {
        Http.Request request = authenticated(
                Helpers.fakeRequest("POST", "/api/v1/sales/invoices/41/payment")
                        .header("X-Branch-Id", "2")
                        .bodyJson(Json.parse("{\"amountPaid\":1.234,\"paymentMethod\":\"CASH\"}")),
                "SP", 7, List.of(2));

        Result result = controller.confirmPayment(request, 41L);

        assertEquals(Http.Status.BAD_REQUEST, result.status());
        verifyNoInteractions(invoiceService);
    }

    @Test
    void paymentConfirmationRejectsUnprivilegedRole() {
        Http.Request request = authenticated(
                Helpers.fakeRequest("POST", "/api/v1/sales/invoices/41/payment")
                        .header("X-Branch-Id", "2")
                        .bodyJson(Json.parse("{\"amountPaid\":1000,\"paymentMethod\":\"CASH\"}")),
                "WH", 7, List.of(2));

        Result result = controller.confirmPayment(request, 41L);

        assertEquals(Http.Status.FORBIDDEN, result.status());
        verifyNoInteractions(invoiceService);
    }

    @Test
    void successfulInvoiceCancellationRecordsAudit() {
        when(invoiceService.canCancelInvoice(41L, 2L)).thenReturn(true);
        when(invoiceService.cancelInvoice(eq(41L), eq(2L), any())).thenReturn(true);
        Http.Request request = authenticated(
                Helpers.fakeRequest("POST", "/api/v1/sales/invoices/41/cancel")
                        .header("X-Branch-Id", "2"),
                "AD", 7, List.of(2));

        Result result = controller.cancelInvoice(request, 41L);

        assertEquals(Http.Status.OK, result.status());
        verify(auditLogClient).record(
                same(request),
                eq("INVOICE_CANCELLED"),
                eq("Invoice"),
                eq(41L),
                eq("cancelled"));
    }

    private Http.Request authenticated(
            Http.RequestBuilder request, String role, int userId, List<Integer> branchIds) {
        return request.build().addAttr(
                JwtIdentity.REQUEST_IDENTITY,
                new JwtIdentity(userId, role, branchIds, null));
    }
}
