package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import models.common.ErrorResponse;
import models.stocktakes.Stocktake;
import models.stocktakes.StocktakeCompleteRequest;
import models.stocktakes.StocktakeCreateRequest;
import models.stocktakes.StocktakeItemCountRequest;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import services.StocktakeService;

import javax.inject.Inject;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * REST Controller cho BE-33: Quản lý phiếu kiểm kê kho (/api/v1/inventory/stocktakes).
 */
public class StocktakeController extends Controller {

    private final StocktakeService stocktakeService;
    private final ObjectMapper objectMapper;

    @Inject
    public StocktakeController(StocktakeService stocktakeService, ObjectMapper objectMapper) {
        this.stocktakeService = stocktakeService;
        this.objectMapper = objectMapper;
    }

    /**
     * POST /api/v1/inventory/stocktakes — Tạo phiếu kiểm kê mới.
     */
    public Result create(Http.Request request) {
        try {
            JsonNode body = request.body().asJson();
            if (body == null || body.isNull()) {
                return errorResult(BAD_REQUEST, "INVALID_REQUEST", "Body JSON không hợp lệ");
            }
            StocktakeCreateRequest req = objectMapper.treeToValue(body, StocktakeCreateRequest.class);
            Stocktake created = stocktakeService.createStocktake(req);
            return created(Json.toJson(created));
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "VALIDATION_ERROR", ex.getMessage());
        } catch (Exception ex) {
            return errorResult(INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", ex.getMessage());
        }
    }

    /**
     * GET /api/v1/inventory/stocktakes — Danh sách phiếu kiểm kê.
     */
    public Result list(Http.Request request) {
        try {
            Long branchId = parseLongQuery(request, "branchId");
            String status = request.queryString("status").orElse(null);
            List<Stocktake> list = stocktakeService.getStocktakes(branchId, status);
            return ok(Json.toJson(list));
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "INVALID_QUERY", ex.getMessage());
        }
    }

    /**
     * GET /api/v1/inventory/stocktakes/:id — Chi tiết phiếu kiểm kê.
     */
    public Result getById(Long id) {
        Optional<Stocktake> found = stocktakeService.getStocktakeById(id);
        if (found.isEmpty()) {
            return errorResult(NOT_FOUND, "NOT_FOUND", "Không tìm thấy phiếu kiểm kê #" + id);
        }
        return ok(Json.toJson(found.get()));
    }

    /**
     * PUT /api/v1/inventory/stocktakes/:id/items — Cập nhật số lượng đếm thực tế.
     */
    public Result updateItems(Long id, Http.Request request) {
        try {
            JsonNode body = request.body().asJson();
            if (body == null || !body.isArray()) {
                return errorResult(BAD_REQUEST, "INVALID_REQUEST", "Body phải là mảng JSON các dòng kiểm kê");
            }
            StocktakeItemCountRequest[] itemsArray = objectMapper.treeToValue(body, StocktakeItemCountRequest[].class);
            Stocktake updated = stocktakeService.updateCountedItems(id, Arrays.asList(itemsArray));
            return ok(Json.toJson(updated));
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "VALIDATION_ERROR", ex.getMessage());
        } catch (IllegalStateException ex) {
            return errorResult(CONFLICT, "INVALID_STATE", ex.getMessage());
        } catch (Exception ex) {
            return errorResult(INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", ex.getMessage());
        }
    }

    /**
     * POST /api/v1/inventory/stocktakes/:id/complete — Hoàn tất và cân bằng tồn kho.
     */
    public Result complete(Long id, Http.Request request) {
        try {
            JsonNode body = request.body().asJson();
            StocktakeCompleteRequest req = (body != null && !body.isNull())
                    ? objectMapper.treeToValue(body, StocktakeCompleteRequest.class)
                    : new StocktakeCompleteRequest();
            Stocktake completed = stocktakeService.completeStocktake(id, req);
            return ok(Json.toJson(completed));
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