package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.typesafe.config.Config;
import errors.ApiException;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import security.TokenInvalidException;
import security.TokenService;
import services.AuditService;
import services.AuthService;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

@Singleton
public final class InternalAuditController extends Controller {
    private static final Logger LOGGER = Logger.getLogger(InternalAuditController.class.getName());
    private static final Pattern ACTION_CODE = Pattern.compile("[A-Z][A-Z0-9_]{0,63}");
    private static final Pattern ENTITY_NAME = Pattern.compile("[A-Za-z][A-Za-z0-9_.-]{0,63}");

    private final AuditService auditService;
    private final AuthService authService;
    private final String expectedServiceToken;

    @Inject
    public InternalAuditController(AuditService auditService, AuthService authService, Config config) {
        this.auditService = auditService;
        this.authService = authService;
        this.expectedServiceToken = config.hasPath("audit.service-token")
                ? config.getString("audit.service-token")
                : null;
        if (expectedServiceToken != null
                && !expectedServiceToken.isBlank()
                && expectedServiceToken.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("AUDIT_SERVICE_TOKEN must be at least 32 bytes");
        }
    }

    public Result write(Http.Request request) {
        String requestId = request.header("X-Request-Id")
                .filter(value -> value.length() <= 128 && value.matches("[A-Za-z0-9._:-]+"))
                .orElseGet(() -> UUID.randomUUID().toString());

        String bearer = request.header("Authorization")
                .filter(value -> value.regionMatches(true, 0, "Bearer ", 0, 7))
                .map(value -> value.substring(7).trim())
                .filter(value -> !value.isEmpty())
                .orElse(null);
        if (bearer == null) {
            return error(Http.Status.UNAUTHORIZED, "UNAUTHORIZED",
                    "A valid Bearer token is required", requestId);
        }

        TokenService.TokenPayload identity;
        try {
            identity = authService.verifyAndCheckStatus(bearer);
        } catch (ApiException exception) {
            return error(exception.getStatus(), exception.getCode(), exception.getMessage(), requestId);
        } catch (TokenInvalidException exception) {
            return error(Http.Status.UNAUTHORIZED, "UNAUTHORIZED",
                    "A valid Bearer token is required", requestId);
        } catch (RuntimeException exception) {
            LOGGER.log(Level.SEVERE,
                    "Internal audit JWT validation failed: requestId=" + requestId,
                    exception);
            return error(Http.Status.INTERNAL_SERVER_ERROR, "AUDIT_AUTHENTICATION_FAILED",
                    "Audit actor authentication could not be completed", requestId);
        }

        if (expectedServiceToken == null || expectedServiceToken.isBlank()) {
            return error(Http.Status.FORBIDDEN, "AUDIT_SERVICE_FORBIDDEN",
                    "Internal audit writes are not configured", requestId);
        }

        String providedServiceToken = request.header("X-Audit-Service-Token").orElse(null);
        if (providedServiceToken == null || providedServiceToken.isBlank()) {
            return error(Http.Status.UNAUTHORIZED, "AUDIT_SERVICE_AUTH_REQUIRED",
                    "Internal audit service authentication is required", requestId);
        }
        if (!constantTimeEquals(expectedServiceToken, providedServiceToken)) {
            return error(Http.Status.FORBIDDEN, "AUDIT_SERVICE_FORBIDDEN",
                    "Internal audit service authentication failed", requestId);
        }

        Integer branchId;
        try {
            branchId = selectedBranch(request, identity);
        } catch (ApiException exception) {
            return error(exception.getStatus(), exception.getCode(), exception.getMessage(), requestId);
        }

        JsonNode body = request.body().asJson();
        if (body == null || !body.isObject()
                || body.has("userId") || body.has("branchId")) {
            return error(Http.Status.BAD_REQUEST, "INVALID_AUDIT_EVENT",
                    "Audit event must be an object and cannot provide userId or branchId", requestId);
        }

        JsonNode actionCode = body.get("actionCode");
        JsonNode entityName = body.get("entityName");
        JsonNode entityId = body.get("entityId");
        JsonNode details = body.get("details");
        if (actionCode == null || !actionCode.isTextual()
                || !ACTION_CODE.matcher(actionCode.textValue()).matches()
                || entityName == null || !entityName.isTextual()
                || !ENTITY_NAME.matcher(entityName.textValue()).matches()
                || (entityId != null && !entityId.isNull()
                    && (!entityId.isIntegralNumber() || !entityId.canConvertToLong()
                        || entityId.longValue() < 1))
                || (details != null && !details.isNull() && !details.isTextual())) {
            return error(Http.Status.BAD_REQUEST, "INVALID_AUDIT_EVENT",
                    "Audit event fields are invalid", requestId);
        }

        Long parsedEntityId = entityId == null || entityId.isNull() ? null : entityId.longValue();
        String parsedDetails = details == null || details.isNull() ? null : details.textValue();
        try {
            Long auditLogId = auditService.writeFromService(
                    identity.getUserId(),
                    branchId,
                    actionCode.textValue(),
                    entityName.textValue(),
                    parsedEntityId,
                    parsedDetails);
            ObjectNode response = Json.newObject();
            response.put("success", true);
            response.put("auditLogId", auditLogId);
            response.put("requestId", requestId);
            return ok(response).withHeader("X-Request-Id", requestId);
        } catch (RuntimeException exception) {
            LOGGER.log(Level.SEVERE,
                    "Internal audit write failed: actionCode=" + actionCode.textValue()
                            + ", requestId=" + requestId,
                    exception);
            return error(Http.Status.INTERNAL_SERVER_ERROR, "AUDIT_WRITE_FAILED",
                    "Audit log could not be persisted", requestId);
        }
    }

    private Integer selectedBranch(Http.Request request, TokenService.TokenPayload identity) {
        String requestedBranch = request.header("X-Branch-Id").orElse(null);
        if (requestedBranch == null) {
            return identity.getCurrentBranchId();
        }
        try {
            int branchId = Integer.parseInt(requestedBranch);
            if (branchId < 1) {
                throw new NumberFormatException("branch id must be positive");
            }
            if (identity.getBranchIds() == null || !identity.getBranchIds().contains(branchId)) {
                throw ApiException.forbidden("BRANCH_FORBIDDEN",
                        "Selected branch is not assigned to the authenticated user");
            }
            return branchId;
        } catch (NumberFormatException exception) {
            throw ApiException.badRequest("INVALID_BRANCH_ID", "X-Branch-Id must be a positive integer");
        }
    }

    private static boolean constantTimeEquals(String expected, String provided) {
        byte[] expectedBytes = expected.getBytes(StandardCharsets.UTF_8);
        byte[] providedBytes = provided.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expectedBytes, providedBytes);
    }

    private Result error(int status, String code, String message, String requestId) {
        ObjectNode body = Json.newObject();
        body.put("success", false);
        body.put("code", code);
        body.put("message", message);
        body.put("requestId", requestId);
        return status(status, body).as("application/json").withHeader("X-Request-Id", requestId);
    }
}
