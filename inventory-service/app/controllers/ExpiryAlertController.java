package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import models.alerts.LowStockActionRequest;
import models.common.ErrorResponse;
import models.expiry.ExpiryAlert;
import models.expiry.ExpiryWindowRequest;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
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
            Long branchId = parseLongQuery(request, "branchId");
            String status = request.queryString("status").orElse(null);
            String severity = request.queryString("severity").orElse(null);
            List<ExpiryAlert> result = expiryAlertService.getAlerts(branchId, status, severity);
            return ok(Json.toJson(result));
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "INVALID_QUERY", ex.getMessage());
        }
    }

    public Result getById(Long id) {
        Optional<ExpiryAlert> found = expiryAlertService.getAlertById(id);
        if (found.isEmpty()) {
            return errorResult(NOT_FOUND, "NOT_FOUND", "Không tìm thấy cảnh báo cận date #" + id);
        }
        return ok(Json.toJson(found.get()));
    }

    public Result scan(Http.Request request) {
        try {
            Long branchId = parseLongQuery(request, "branchId");
            List<ExpiryAlert> alerts = expiryAlertService.scanExpiryAlerts(branchId);
            return ok(Json.toJson(alerts));
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "INVALID_QUERY", ex.getMessage());
        }
    }

    public Result updateWarningWindow(Http.Request request) {
        try {
            JsonNode body = request.body().asJson();
            if (body == null || body.isNull()) {
                return errorResult(BAD_REQUEST, "INVALID_REQUEST", "Body JSON không hợp lệ");
            }
            ExpiryWindowRequest req = objectMapper.treeToValue(body, ExpiryWindowRequest.class);
            List<ExpiryAlert> updated = expiryAlertService.updateWarningWindow(req);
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
            ExpiryAlert resolved = expiryAlertService.resolveAlert(id, req);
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
            ExpiryAlert ignored = expiryAlertService.ignoreAlert(id, req);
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