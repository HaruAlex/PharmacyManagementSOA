package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import models.common.ErrorResponse;
import models.fefo.FefoDeductRequest;
import models.fefo.FefoOperationResult;
import models.fefo.FefoRestoreRequest;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import services.FefoStockService;

import javax.inject.Inject;
import java.util.Collections;
import java.util.Optional;

/**
 * REST Controller cho BE-37: Trừ tồn theo FEFO và hoàn tồn cho Sales Service.
 */
public class FefoStockController extends Controller {

    private final FefoStockService fefoStockService;
    private final ObjectMapper objectMapper;

    @Inject
    public FefoStockController(FefoStockService fefoStockService, ObjectMapper objectMapper) {
        this.fefoStockService = fefoStockService;
        this.objectMapper = objectMapper;
    }

    public Result deduct(Http.Request request) {
        try {
            JsonNode body = request.body().asJson();
            if (body == null || body.isNull()) {
                return errorResult(BAD_REQUEST, "INVALID_REQUEST", "Body JSON không hợp lệ");
            }
            FefoDeductRequest req = objectMapper.treeToValue(body, FefoDeductRequest.class);
            FefoOperationResult result = fefoStockService.deductByFefo(req);
            return ok(Json.toJson(result));
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "VALIDATION_ERROR", ex.getMessage());
        } catch (IllegalStateException ex) {
            return errorResult(CONFLICT, "INSUFFICIENT_FEFO_STOCK", ex.getMessage());
        } catch (Exception ex) {
            return errorResult(INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", ex.getMessage());
        }
    }

    public Result restore(Http.Request request) {
        try {
            JsonNode body = request.body().asJson();
            if (body == null || body.isNull()) {
                return errorResult(BAD_REQUEST, "INVALID_REQUEST", "Body JSON không hợp lệ");
            }
            FefoRestoreRequest req = objectMapper.treeToValue(body, FefoRestoreRequest.class);
            FefoOperationResult result = fefoStockService.restoreStock(req);
            return ok(Json.toJson(result));
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "VALIDATION_ERROR", ex.getMessage());
        } catch (IllegalStateException ex) {
            return errorResult(CONFLICT, "INVALID_RESTORE_STATE", ex.getMessage());
        } catch (Exception ex) {
            return errorResult(INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", ex.getMessage());
        }
    }

    public Result getByReferenceCode(String referenceCode) {
        Optional<FefoOperationResult> found = fefoStockService.getOperationByReferenceCode(referenceCode);
        if (found.isEmpty()) {
            return errorResult(NOT_FOUND, "NOT_FOUND", "Không tìm thấy giao dịch FEFO cho mã: " + referenceCode);
        }
        return ok(Json.toJson(found.get()));
    }

    private Result errorResult(int statusCode, String code, String message) {
        ErrorResponse payload = new ErrorResponse(code, message, Collections.emptyMap());
        return status(statusCode, Json.toJson(payload));
    }
}