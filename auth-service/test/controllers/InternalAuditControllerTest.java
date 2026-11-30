package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.typesafe.config.ConfigFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import play.libs.Json;
import play.mvc.Http;
import play.mvc.Result;
import play.test.Helpers;
import security.TokenService;
import services.AuditService;
import services.AuthService;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class InternalAuditControllerTest {
    private static final String SERVICE_TOKEN =
            "test-only-audit-service-token-not-a-real-secret";

    private AuditService auditService;
    private AuthService authService;
    private InternalAuditController controller;

    @BeforeEach
    void setUp() {
        auditService = mock(AuditService.class);
        authService = mock(AuthService.class);
        when(authService.verifyAndCheckStatus("valid-user-jwt"))
                .thenReturn(new TokenService.TokenPayload(42, "SP", List.of(5, 6), 5, "jti"));
        when(auditService.writeFromService(anyInt(), any(), anyString(), anyString(), any(), any()))
                .thenReturn(99L);
        controller = new InternalAuditController(
                auditService,
                authService,
                ConfigFactory.parseString("audit.service-token = \"" + SERVICE_TOKEN + "\""));
    }

    @Test
    void rejectsRequestWithoutUserJwt() {
        Result result = controller.write(Helpers.fakeRequest("POST", "/internal/audit")
                .header("X-Audit-Service-Token", SERVICE_TOKEN)
                .bodyJson(validEvent())
                .build());

        assertError(result, Http.Status.UNAUTHORIZED, "UNAUTHORIZED");
        verifyNoInteractions(authService, auditService);
    }

    @Test
    void rejectsMissingOrInvalidServiceSecret() {
        Result missing = controller.write(request(validEvent(), false, null, "5"));
        Result invalid = controller.write(request(validEvent(), true, "wrong-service-secret", "5"));

        assertError(missing, Http.Status.UNAUTHORIZED, "AUDIT_SERVICE_AUTH_REQUIRED");
        assertError(invalid, Http.Status.FORBIDDEN, "AUDIT_SERVICE_FORBIDDEN");
        verify(auditService, never()).writeFromService(anyInt(), any(), anyString(), anyString(), any(), any());
    }

    @Test
    void disablesWritesWhenServerSecretIsNotConfigured() {
        InternalAuditController disabledController = new InternalAuditController(
                auditService, authService, ConfigFactory.empty());

        Result result = disabledController.write(request(validEvent(), true, SERVICE_TOKEN, "5"));

        assertError(result, Http.Status.FORBIDDEN, "AUDIT_SERVICE_FORBIDDEN");
        verify(auditService, never()).writeFromService(anyInt(), any(), anyString(), anyString(), any(), any());
    }

    @Test
    void writesAuditUsingActorAndBranchFromVerifiedJwt() {
        Result result = controller.write(request(validEvent(), true, SERVICE_TOKEN, "6"));

        assertEquals(Http.Status.OK, result.status());
        JsonNode response = Json.parse(Helpers.contentAsString(result));
        assertTrue(response.get("success").asBoolean());
        assertEquals(99L, response.get("auditLogId").asLong());
        verify(auditService).writeFromService(
                eq(42), eq(6), eq("INVOICE_CANCELLED"), eq("Invoice"), eq(123L), eq("cancelled"));
    }

    @Test
    void rejectsBodyActorOrBranchOverridesAndUnassignedBranch() {
        Result bodyOverride = controller.write(request(
                Json.parse("{\"actionCode\":\"INVOICE_CANCELLED\",\"entityName\":\"Invoice\","
                        + "\"entityId\":123,\"userId\":8,\"branchId\":6}"),
                true, SERVICE_TOKEN, "5"));
        Result unassignedBranch = controller.write(request(validEvent(), true, SERVICE_TOKEN, "99"));

        assertError(bodyOverride, Http.Status.BAD_REQUEST, "INVALID_AUDIT_EVENT");
        assertError(unassignedBranch, Http.Status.FORBIDDEN, "BRANCH_FORBIDDEN");
        verify(auditService, never()).writeFromService(anyInt(), any(), anyString(), anyString(), any(), any());
    }

    private Http.Request request(JsonNode body, boolean includeSecret, String secret, String branchId) {
        Http.RequestBuilder builder = Helpers.fakeRequest("POST", "/internal/audit")
                .header("Authorization", "Bearer valid-user-jwt")
                .header("X-Request-Id", "audit-test-1")
                .bodyJson(body);
        if (branchId != null) {
            builder.header("X-Branch-Id", branchId);
        }
        if (includeSecret && secret != null) {
            builder.header("X-Audit-Service-Token", secret);
        }
        return builder.build();
    }

    private JsonNode validEvent() {
        return Json.parse("{\"actionCode\":\"INVOICE_CANCELLED\",\"entityName\":\"Invoice\","
                + "\"entityId\":123,\"details\":\"cancelled\"}");
    }

    private void assertError(Result result, int status, String code) {
        assertEquals(status, result.status());
        JsonNode body = Json.parse(Helpers.contentAsString(result));
        assertFalse(body.get("success").asBoolean());
        assertEquals(code, body.get("code").asText());
        assertTrue(body.hasNonNull("requestId"));
    }
}
