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
            Long branchId = parseLongQuery(request, "branchId");
            String status = request.queryString("status").orElse(null);
            String severity = request.queryString("severity").orElse(null);
            List<LowStockAlert> result = alertService.getAlerts(branchId, status, severity);
            return ok(Json.toJson(result));
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "INVALID_QUERY", ex.getMessage());
        }
    }

    public Result getById(Long id) {
        Optional<LowStockAlert> found = alertService.getAlertById(id);
        if (found.isEmpty()) {
            return errorResult(NOT_FOUND, "NOT_FOUND", "Không tìm thấy cảnh báo #" + id);
        }
        return ok(Json.toJson(found.get()));
    }

    public Result scan(Http.Request request) {
        try {
            Long branchId = parseLongQuery(request, "branchId");
            List<LowStockAlert> alerts = alertService.scanLowStock(branchId);
            return ok(Json.toJson(alerts));
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "INVALID_QUERY", ex.getMessage());
        }
    }

    public Result updateThreshold(Http.Request request) {
        try {
            JsonNode body = request.body().asJson();
            if (body == null || body.isNull()) {
                return errorResult(BAD_REQUEST, "INVALID_REQUEST", "Body JSON không hợp lệ");
            }
            LowStockThresholdRequest req = objectMapper.treeToValue(body, LowStockThresholdRequest.class);
            List<LowStockAlert> updated = alertService.updateThreshold(req);
            return ok(Json.toJson(updated));
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "VALIDATION_ERROR", ex.getMessage());
        } catch (Exception ex) {
            return errorResult(INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", ex.getMessage());
        }
    }

    public Result resolve(Long id, Http.Request request) {
        try {
            JsonNode body = request.body().asJson();
            LowStockActionRequest req = (body != null && !body.isNull())
                    ? objectMapper.treeToValue(body, LowStockActionRequest.class)
                    : new LowStockActionRequest();
            LowStockAlert resolved = alertService.resolveAlert(id, req);
            return ok(Json.toJson(resolved));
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
            JsonNode body = request.body().asJson();
            LowStockActionRequest req = (body != null && !body.isNull())
                    ? objectMapper.treeToValue(body, LowStockActionRequest.class)
                    : new LowStockActionRequest();
            LowStockAlert ignored = alertService.ignoreAlert(id, req);
            return ok(Json.toJson(ignored));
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