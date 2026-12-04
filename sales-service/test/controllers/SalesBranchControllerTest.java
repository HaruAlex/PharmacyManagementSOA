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

        Result result = controller.completeInvoice(request, 41L);

        assertEquals(Http.Status.BAD_REQUEST, result.status());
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
