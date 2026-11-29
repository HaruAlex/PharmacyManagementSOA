package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import models.adjustments.StockAdjustment;
import models.adjustments.StockAdjustmentActionRequest;
import models.adjustments.StockAdjustmentCreateRequest;
import models.common.ErrorResponse;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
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

    @Inject
    public StockAdjustmentController(StockAdjustmentService adjustmentService, ObjectMapper objectMapper) {
        this.adjustmentService = adjustmentService;
        this.objectMapper = objectMapper;
    }

    public Result create(Http.Request request) {
        try {
            JsonNode body = request.body().asJson();
            if (body == null || body.isNull()) {
                return errorResult(BAD_REQUEST, "INVALID_REQUEST", "Body JSON không hợp lệ");
            }
            StockAdjustmentCreateRequest req = objectMapper.treeToValue(body, StockAdjustmentCreateRequest.class);
            StockAdjustment created = adjustmentService.createAdjustment(req);
            return created(Json.toJson(created));
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "VALIDATION_ERROR", ex.getMessage());
        } catch (Exception ex) {
            return errorResult(INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", ex.getMessage());
        }
    }

    public Result list(Http.Request request) {
        try {
            Long branchId = parseLongQuery(request, "branchId");
            String status = request.queryString("status").orElse(null);
            List<StockAdjustment> list = adjustmentService.getAdjustments(branchId, status);
            return ok(Json.toJson(list));
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "INVALID_QUERY", ex.getMessage());
        }
    }

    public Result getById(Long id) {
        Optional<StockAdjustment> found = adjustmentService.getAdjustmentById(id);
        if (found.isEmpty()) {
            return errorResult(NOT_FOUND, "NOT_FOUND", "Không tìm thấy phiếu điều chỉnh #" + id);
        }
        return ok(Json.toJson(found.get()));
    }

    public Result approve(Long id, Http.Request request) {
        try {
            JsonNode body = request.body().asJson();
            StockAdjustmentActionRequest req = (body != null && !body.isNull())
                    ? objectMapper.treeToValue(body, StockAdjustmentActionRequest.class)
                    : new StockAdjustmentActionRequest();
            StockAdjustment approved = adjustmentService.approveAdjustment(id, req);
            return ok(Json.toJson(approved));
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
            JsonNode body = request.body().asJson();
            StockAdjustmentActionRequest req = (body != null && !body.isNull())
                    ? objectMapper.treeToValue(body, StockAdjustmentActionRequest.class)
                    : new StockAdjustmentActionRequest();
            StockAdjustment cancelled = adjustmentService.cancelAdjustment(id, req);
            return ok(Json.toJson(cancelled));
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