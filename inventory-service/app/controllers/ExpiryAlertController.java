package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import models.alerts.LowStockActionRequest;
import models.common.ErrorResponse;
import models.expiry.ExpiryAlert;
import models.expiry.ExpiryWindowRequest;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import security.BranchContext.BranchContextException;
import services.ExpiryAlertService;

import javax.inject.Inject;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * REST Controller cho BE-36: Cảnh báo thuốc cận date.
 */
public class ExpiryAlertController extends Controller {

    private final ExpiryAlertService expiryAlertService;
    private final ObjectMapper objectMapper;

    @Inject
    public ExpiryAlertController(ExpiryAlertService expiryAlertService, ObjectMapper objectMapper) {
        this.expiryAlertService = expiryAlertService;
        this.objectMapper = objectMapper;
    }

    public Result list(Http.Request request) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            Long requestedBranchId = parseLongQuery(request, "branchId");
            Long branchId = InventoryBranchSupport.readScope(request, requestedBranchId);
            String status = request.queryString("status").orElse(null);
            String severity = request.queryString("severity").orElse(null);
            List<ExpiryAlert> result = expiryAlertService.getAlerts(branchId, status, severity);
            return ok(Json.toJson(result));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "INVALID_QUERY", ex.getMessage());
        }
    }

    public Result getById(Http.Request request, Long id) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            Optional<ExpiryAlert> found = expiryAlertService.getAlertById(
                    id, InventoryBranchSupport.readScope(request));
            if (found.isEmpty()) {
                return errorResult(NOT_FOUND, "NOT_FOUND", "Không tìm thấy cảnh báo cận date #" + id);
            }
            return ok(Json.toJson(found.get()));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        }
    }

    public Result scan(Http.Request request) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            long branchId = InventoryBranchSupport.requireWriteBranch(request);
            verifyQueryBranch(request, branchId);
            List<ExpiryAlert> alerts = expiryAlertService.scanExpiryAlerts(branchId);
            return ok(Json.toJson(alerts));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "INVALID_QUERY", ex.getMessage());
        }
    }

    public Result updateWarningWindow(Http.Request request) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            long branchId = InventoryBranchSupport.requireWriteBranch(request);
            JsonNode body = request.body().asJson();
            if (body == null || body.isNull()) {
                return errorResult(BAD_REQUEST, "INVALID_REQUEST", "Body JSON không hợp lệ");
            }
            ExpiryWindowRequest req = objectMapper.treeToValue(body, ExpiryWindowRequest.class);
            InventoryBranchSupport.verifyBodyBranch(body, branchId);
            InventoryBranchSupport.verifyBodyActor(body, "updatedBy", InventoryBranchSupport.actorId(request));
            req.setBranchId(branchId);
            req.setUpdatedBy(InventoryBranchSupport.actorId(request));
            List<ExpiryAlert> updated = expiryAlertService.updateWarningWindow(req);
            return ok(Json.toJson(updated));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "VALIDATION_ERROR", ex.getMessage());
        } catch (JsonProcessingException ex) {
            return errorResult(BAD_REQUEST, "INVALID_REQUEST", "Body JSON không đúng định dạng");
        } catch (RuntimeException ex) {
            return errorResult(INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", ex.getMessage());
        }
    }

    public Result resolve(Long id, Http.Request request) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            long branchId = InventoryBranchSupport.requireWriteBranch(request);
            JsonNode body = request.body().asJson();
            LowStockActionRequest req = (body != null && !body.isNull())
                    ? objectMapper.treeToValue(body, LowStockActionRequest.class)
                    : new LowStockActionRequest();
            InventoryBranchSupport.verifyBodyActor(body, "actorId", InventoryBranchSupport.actorId(request));
            req.setActorId(InventoryBranchSupport.actorId(request));
            ExpiryAlert resolved = expiryAlertService.resolveAlert(id, branchId, req);
            return ok(Json.toJson(resolved));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "VALIDATION_ERROR", ex.getMessage());
        } catch (IllegalStateException ex) {
            return errorResult(CONFLICT, "INVALID_STATE", ex.getMessage());
        } catch (JsonProcessingException ex) {
            return errorResult(BAD_REQUEST, "INVALID_REQUEST", "Body JSON không đúng định dạng");
        } catch (RuntimeException ex) {
            return errorResult(INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", ex.getMessage());
        }
    }

    public Result ignore(Long id, Http.Request request) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            long branchId = InventoryBranchSupport.requireWriteBranch(request);
            JsonNode body = request.body().asJson();
            LowStockActionRequest req = (body != null && !body.isNull())
                    ? objectMapper.treeToValue(body, LowStockActionRequest.class)
                    : new LowStockActionRequest();
            InventoryBranchSupport.verifyBodyActor(body, "actorId", InventoryBranchSupport.actorId(request));
            req.setActorId(InventoryBranchSupport.actorId(request));
            ExpiryAlert ignored = expiryAlertService.ignoreAlert(id, branchId, req);
            return ok(Json.toJson(ignored));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "VALIDATION_ERROR", ex.getMessage());
        } catch (IllegalStateException ex) {
            return errorResult(CONFLICT, "INVALID_STATE", ex.getMessage());
        } catch (JsonProcessingException ex) {
            return errorResult(BAD_REQUEST, "INVALID_REQUEST", "Body JSON không đúng định dạng");
        } catch (RuntimeException ex) {
            return errorResult(INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", ex.getMessage());
        }
    }

    private Result errorResult(int statusCode, String code, String message) {
        ErrorResponse payload = new ErrorResponse(code, message, Collections.emptyMap());
        return status(statusCode, Json.toJson(payload));
    }

    private Long parseLongQuery(Http.Request request, String paramName) {
        return request.queryString(paramName)
                .map(val -> {
                    try {
                        return Long.parseLong(val);
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("Tham số " + paramName + " phải là số nguyên");
                    }
                })
                .orElse(null);
    }

    private void verifyQueryBranch(Http.Request request, long selectedBranchId) {
        Long requestedBranchId = parseLongQuery(request, "branchId");
        if (requestedBranchId != null && requestedBranchId != selectedBranchId) {
            throw new BranchContextException(
                    Http.Status.FORBIDDEN,
                    "BRANCH_FORBIDDEN",
                    "The query branchId does not match the selected branch");
        }
    }
}