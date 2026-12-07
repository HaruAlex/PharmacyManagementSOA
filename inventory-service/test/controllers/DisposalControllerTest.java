package controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import integration.audit.AuditLogClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import play.libs.Json;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;
import security.JwtIdentity;
import services.StockDisposalService;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.*;

class DisposalControllerTest {

    private StockDisposalService service;
    private DisposalController controller;

    @BeforeEach
    void setUp() {
        service = mock(StockDisposalService.class);
        controller = new DisposalController(service, Json.mapper(), mock(AuditLogClient.class));
    }

    @Test
    void listUsesAuthenticatedBranchScope() {
        when(service.getDisposalsByBranch(2L)).thenReturn(List.of());

        Result result = controller.list(authenticated("WH", 2));

        assertEquals(Http.Status.OK, result.status());
        verify(service).getDisposalsByBranch(2L);
    }

    @Test
    void salesRoleCannotReadDisposals() {
        Result result = controller.list(authenticated("SP", 2));

        assertEquals(Http.Status.FORBIDDEN, result.status());
        verifyNoInteractions(service);
    }

    private Http.Request authenticated(String role, int branchId) {
        return Helpers.fakeRequest("GET", "/api/v1/inventory/disposals")
                .header("X-Branch-Id", Integer.toString(branchId))
                .build()
                .addAttr(JwtIdentity.REQUEST_IDENTITY, new JwtIdentity(7, role, List.of(branchId), null));
    }
}
