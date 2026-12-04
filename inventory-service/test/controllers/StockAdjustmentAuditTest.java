package controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import integration.audit.AuditLogClient;
import models.adjustments.StockAdjustment;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;
import security.JwtIdentity;
import services.StockAdjustmentService;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class StockAdjustmentAuditTest {
    private StockAdjustmentService adjustmentService;
    private AuditLogClient auditLogClient;
    private StockAdjustmentController controller;

    @BeforeEach
    void setUp() {
        adjustmentService = mock(StockAdjustmentService.class);
        auditLogClient = mock(AuditLogClient.class);
        controller = new StockAdjustmentController(
                adjustmentService, new ObjectMapper(), auditLogClient);
    }

    @Test
    void approvingAdjustmentRecordsAuditAfterServiceSucceeds() {
        StockAdjustment approved = new StockAdjustment();
        approved.setId(41L);
        approved.setStatus(StockAdjustment.STATUS_APPROVED);
        when(adjustmentService.approveAdjustment(
                eq(41L), eq(2L), any(), eq(7L))).thenReturn(approved);
        Http.Request request = authenticatedRequest("PUT", "/api/v1/inventory/adjustments/41/approve");

        Result result = controller.approve(41L, request);

        assertEquals(Http.Status.OK, result.status());
        verify(auditLogClient).record(
                same(request),
                eq("STOCK_ADJUSTMENT_APPROVED"),
                eq("StockAdjustment"),
                eq(41L),
                eq("approved"));
    }

    private Http.Request authenticatedRequest(String method, String path) {
        return Helpers.fakeRequest(method, path)
                .header("Authorization", "Bearer user-jwt")
                .header("X-Branch-Id", "2")
                .header("X-Request-Id", "inventory-audit-test")
                .build()
                .addAttr(JwtIdentity.REQUEST_IDENTITY,
                        new JwtIdentity(7, "WH", List.of(2), null));
    }
}
