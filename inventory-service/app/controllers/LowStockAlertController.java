package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import models.alerts.LowStockActionRequest;
import models.alerts.LowStockAlert;
import models.alerts.LowStockThresholdRequest;
import models.common.ErrorResponse;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import security.BranchContext.BranchContextException;
import services.LowStockAlertService;

import javax.inject.Inject;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * REST Controller cho BE-35: Cảnh báo tồn kho tối thiểu (/api/v1/inventory/alerts/low-stock).
 */
public class LowStockAlertController extends Controller {

    private final LowStockAlertService alertService;
    private final ObjectMapper objectMapper;

    @Inject
    public LowStockAlertController(LowStockAlertService alertService, ObjectMapper objectMapper) {
        this.alertService = alertService;
        this.objectMapper = objectMapper;
    }

    public Result list(Http.Request request) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            Long requestedBranchId = parseLongQuery(request, "branchId");
            Long branchId = InventoryBranchSupport.readScope(request, requestedBranchId);
            String status = request.queryString("status").orElse(null);
            String severity = request.queryString("severity").orElse(null);
            List<LowStockAlert> result = alertService.getAlerts(branchId, status, severity);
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
            Optional<LowStockAlert> found = alertService.getAlertById(id, InventoryBranchSupport.readScope(request));
            if (found.isEmpty()) {
                return errorResult(NOT_FOUND, "NOT_FOUND", "Không tìm thấy cảnh báo #" + id);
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
            Long requestedBranchId = parseLongQuery(request, "branchId");
            if (requestedBranchId != null) {
                InventoryBranchSupport.context(request).requirePathBranch(requestedBranchId);
            }
            List<LowStockAlert> alerts = alertService.scanLowStock(branchId);
            return ok(Json.toJson(alerts));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "INVALID_QUERY", ex.getMessage());
        }
    }

    public Result updateThreshold(Http.Request request) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            long branchId = InventoryBranchSupport.requireWriteBranch(request);
            long actorId = InventoryBranchSupport.actorId(request);
            JsonNode body = request.body().asJson();
            if (body == null || body.isNull()) {
                return errorResult(BAD_REQUEST, "INVALID_REQUEST", "Body JSON không hợp lệ");
            }
            InventoryBranchSupport.verifyBodyBranch(body, branchId);
            InventoryBranchSupport.verifyBodyActor(body, "updatedBy", actorId);
            LowStockThresholdRequest req = objectMapper.treeToValue(body, LowStockThresholdRequest.class);
            req.setBranchId(branchId);
            req.setUpdatedBy(actorId);
            List<LowStockAlert> updated = alertService.updateThreshold(req, branchId);
            return ok(Json.toJson(updated));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "VALIDATION_ERROR", ex.getMessage());
        } catch (Exception ex) {
            return errorResult(INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", ex.getMessage());
        }
    }

    public Result resolve(Long id, Http.Request request) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            long branchId = InventoryBranchSupport.requireWriteBranch(request);
            long actorId = InventoryBranchSupport.actorId(request);
            JsonNode body = request.body().asJson();
            LowStockActionRequest req = (body != null && !body.isNull())
                    ? objectMapper.treeToValue(body, LowStockActionRequest.class)
                    : new LowStockActionRequest();
            InventoryBranchSupport.verifyBodyActor(body, "actorId", actorId);
            req.setActorId(actorId);
            LowStockAlert resolved = alertService.resolveAlert(id, branchId, req, actorId);
            return ok(Json.toJson(resolved));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "VALIDATION_ERROR", ex.getMessage());
        } catch (IllegalStateException ex) {
            return errorResult(CONFLICT, "INVALID_STATE", ex.getMessage());
        } catch (Exception ex) {
            return errorResult(INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", ex.getMessage());
        }
    }

    public Result ignore(Long id, Http.Request request) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            long branchId = InventoryBranchSupport.requireWriteBranch(request);
            long actorId = InventoryBranchSupport.actorId(request);
            JsonNode body = request.body().asJson();
            LowStockActionRequest req = (body != null && !body.isNull())
                    ? objectMapper.treeToValue(body, LowStockActionRequest.class)
                    : new LowStockActionRequest();
            InventoryBranchSupport.verifyBodyActor(body, "actorId", actorId);
            req.setActorId(actorId);
            LowStockAlert ignored = alertService.ignoreAlert(id, branchId, req, actorId);
            return ok(Json.toJson(ignored));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "VALIDATION_ERROR", ex.getMessage());
        } catch (IllegalStateException ex) {
            return errorResult(CONFLICT, "INVALID_STATE", ex.getMessage());
        } catch (Exception ex) {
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
}