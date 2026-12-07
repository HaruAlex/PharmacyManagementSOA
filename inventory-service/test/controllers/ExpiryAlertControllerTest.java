package controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import play.libs.Json;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;
import security.JwtIdentity;
import services.ExpiryAlertService;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ExpiryAlertControllerTest {

    private ExpiryAlertService service;
    private ExpiryAlertController controller;
    private ObjectMapper mapper;

    @BeforeEach
    public void setUp() {
        service = mock(ExpiryAlertService.class);
        mapper = Json.mapper();
        controller = new ExpiryAlertController(service, mapper);
    }

    @Test
    public void listUsesAuthenticatedBranchScope() {
        when(service.getAlerts(2L, null, null)).thenReturn(List.of());

        Result result = controller.list(authenticated("WH", 2));

        assertEquals(Http.Status.OK, result.status());
        verify(service).getAlerts(2L, null, null);
    }

    @Test
    public void listRejectsUnassignedBranchQuery() {
        Http.Request request = Helpers.fakeRequest("GET", "/api/v1/inventory/alerts/expiry?branchId=3")
                .header("X-Branch-Id", "2")
                .build()
                .addAttr(JwtIdentity.REQUEST_IDENTITY, new JwtIdentity(7, "WH", List.of(2), null));

        Result result = controller.list(request);

        assertEquals(Http.Status.FORBIDDEN, result.status());
        verifyNoInteractions(service);
    }

    @Test
    public void getByIdPassesBranchScopeToService() {
        when(service.getAlertById(15L, 2L)).thenReturn(java.util.Optional.empty());

        Result result = controller.getById(authenticated("WH", 2), 15L);

        assertEquals(Http.Status.NOT_FOUND, result.status());
        verify(service).getAlertById(15L, 2L);
    }

    @Test
    public void salesRoleCannotManageExpiryAlerts() {
        Result result = controller.list(authenticated("SP", 2));

        assertEquals(Http.Status.FORBIDDEN, result.status());
        verifyNoInteractions(service);
    }

    private Http.Request authenticated(String role, int branchId) {
        return Helpers.fakeRequest("GET", "/api/v1/inventory/alerts/expiry")
                .header("X-Branch-Id", Integer.toString(branchId))
                .build()
                .addAttr(JwtIdentity.REQUEST_IDENTITY, new JwtIdentity(7, role, List.of(branchId), null));
    }
}
