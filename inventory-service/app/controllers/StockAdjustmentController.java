package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import integration.audit.AuditLogClient;
import models.adjustments.StockAdjustment;
import models.adjustments.StockAdjustmentActionRequest;
import models.adjustments.StockAdjustmentCreateRequest;
import models.common.ErrorResponse;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import security.BranchContext.BranchContextException;
import services.StockAdjustmentService;

import javax.inject.Inject;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * REST Controller cho BE-34: Quản lý phiếu điều chỉnh tồn kho (/api/v1/inventory/adjustments).
 */
public class StockAdjustmentController extends Controller {

    private final StockAdjustmentService adjustmentService;
    private final ObjectMapper objectMapper;
    private final AuditLogClient auditLogClient;

    @Inject
    public StockAdjustmentController(
            StockAdjustmentService adjustmentService,
            ObjectMapper objectMapper,
            AuditLogClient auditLogClient) {
        this.adjustmentService = adjustmentService;
        this.objectMapper = objectMapper;
        this.auditLogClient = auditLogClient;
    }

    public Result create(Http.Request request) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            long branchId = InventoryBranchSupport.requireWriteBranch(request);
            long actorId = InventoryBranchSupport.actorId(request);
            JsonNode body = request.body().asJson();
            if (body == null || body.isNull()) {
                return errorResult(BAD_REQUEST, "INVALID_REQUEST", "Body JSON không hợp lệ");
            }
            InventoryBranchSupport.verifyBodyBranch(body, branchId);
            InventoryBranchSupport.verifyBodyActor(body, "createdBy", actorId);
            StockAdjustmentCreateRequest req = objectMapper.treeToValue(body, StockAdjustmentCreateRequest.class);
            req.setBranchId(branchId);
            req.setCreatedBy(actorId);
            StockAdjustment created = adjustmentService.createAdjustment(req, branchId, actorId);
            auditLogClient.record(
                    request, "STOCK_ADJUSTMENT_CREATED", "StockAdjustment", created.getId(), "created");
            return created(Json.toJson(created));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "VALIDATION_ERROR", ex.getMessage());
        } catch (Exception ex) {
            return errorResult(INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", ex.getMessage());
        }
    }

    public Result list(Http.Request request) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            Long requestedBranchId = parseLongQuery(request, "branchId");
            Long branchId = InventoryBranchSupport.readScope(request, requestedBranchId);
            String status = request.queryString("status").orElse(null);
            List<StockAdjustment> list = adjustmentService.getAdjustments(branchId, status);
            return ok(Json.toJson(list));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "INVALID_QUERY", ex.getMessage());
        }
    }

    public Result getById(Http.Request request, Long id) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            Optional<StockAdjustment> found = adjustmentService.getAdjustmentById(
                    id, InventoryBranchSupport.readScope(request));
            if (found.isEmpty()) {
                return errorResult(NOT_FOUND, "NOT_FOUND", "Không tìm thấy phiếu điều chỉnh #" + id);
            }
            return ok(Json.toJson(found.get()));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        }
    }

    public Result getLedgerById(Http.Request request, Long id) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            Optional<StockAdjustment> found = adjustmentService.getAdjustmentById(
                    id, InventoryBranchSupport.readScope(request));
            if (found.isEmpty()) {
                return errorResult(NOT_FOUND, "NOT_FOUND", "Không tìm thấy phiếu điều chỉnh #" + id);
            }
            return ok(Json.toJson(adjustmentService.getLedgerByAdjustmentId(id)));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "INVALID_PARAMETER", ex.getMessage());
        }
    }

    public Result approve(Long id, Http.Request request) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            long branchId = InventoryBranchSupport.requireWriteBranch(request);
            long actorId = InventoryBranchSupport.actorId(request);
            JsonNode body = request.body().asJson();
            StockAdjustmentActionRequest req = (body != null && !body.isNull())
                    ? objectMapper.treeToValue(body, StockAdjustmentActionRequest.class)
                    : new StockAdjustmentActionRequest();
            InventoryBranchSupport.verifyBodyActor(body, "actorId", actorId);
            req.setActorId(actorId);
            StockAdjustment approved = adjustmentService.approveAdjustment(id, branchId, req, actorId);
            auditLogClient.record(
                    request, "STOCK_ADJUSTMENT_APPROVED", "StockAdjustment", approved.getId(), "approved");
            return ok(Json.toJson(approved));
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

    public Result cancel(Long id, Http.Request request) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            long branchId = InventoryBranchSupport.requireWriteBranch(request);
            long actorId = InventoryBranchSupport.actorId(request);
            JsonNode body = request.body().asJson();
            StockAdjustmentActionRequest req = (body != null && !body.isNull())
                    ? objectMapper.treeToValue(body, StockAdjustmentActionRequest.class)
                    : new StockAdjustmentActionRequest();
            InventoryBranchSupport.verifyBodyActor(body, "actorId", actorId);
            req.setActorId(actorId);
            StockAdjustment cancelled = adjustmentService.cancelAdjustment(id, branchId, req);
            auditLogClient.record(
                    request, "STOCK_ADJUSTMENT_CANCELLED", "StockAdjustment", cancelled.getId(), "cancelled");
            return ok(Json.toJson(cancelled));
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