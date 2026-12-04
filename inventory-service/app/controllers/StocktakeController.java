package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import models.common.ErrorResponse;
import models.stocktakes.Stocktake;
import models.stocktakes.StocktakeCompleteRequest;
import models.stocktakes.StocktakeComparisonResponse;
import models.stocktakes.StocktakeCreateRequest;
import models.stocktakes.StocktakeItemCountRequest;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import security.BranchContext.BranchContextException;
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
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            long branchId = InventoryBranchSupport.requireWriteBranch(request);
            long actorId = InventoryBranchSupport.actorId(request);
            JsonNode body = request.body().asJson();
            if (body == null || body.isNull()) {
                return errorResult(BAD_REQUEST, "INVALID_REQUEST", "Body JSON không hợp lệ");
            }
            InventoryBranchSupport.verifyBodyBranch(body, branchId);
            InventoryBranchSupport.verifyBodyActor(body, "createdBy", actorId);
            StocktakeCreateRequest req = objectMapper.treeToValue(body, StocktakeCreateRequest.class);
            req.setBranchId(branchId);
            req.setCreatedBy(actorId);
            Stocktake created = stocktakeService.createStocktake(req, branchId, actorId);
            return created(Json.toJson(created));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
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
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            Long requestedBranchId = parseLongQuery(request, "branchId");
            Long branchId = InventoryBranchSupport.readScope(request, requestedBranchId);
            String status = request.queryString("status").orElse(null);
            List<Stocktake> list = stocktakeService.getStocktakes(branchId, status);
            return ok(Json.toJson(list));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (IllegalArgumentException ex) {
            return errorResult(BAD_REQUEST, "INVALID_QUERY", ex.getMessage());
        }
    }

    /**
     * GET /api/v1/inventory/stocktakes/:id — Chi tiết phiếu kiểm kê.
     */
    public Result getById(Http.Request request, Long id) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            Optional<Stocktake> found = stocktakeService.getStocktakeById(
                    id, InventoryBranchSupport.readScope(request));
            if (found.isEmpty()) {
                return errorResult(NOT_FOUND, "NOT_FOUND", "Không tìm thấy phiếu kiểm kê #" + id);
            }
            return ok(Json.toJson(found.get()));
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        }
    }

    /**
     * PUT /api/v1/inventory/stocktakes/:id/items — Cập nhật số lượng đếm thực tế.
     */
    public Result updateItems(Long id, Http.Request request) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            long branchId = InventoryBranchSupport.requireWriteBranch(request);
            JsonNode body = request.body().asJson();
            if (body == null || !body.isArray()) {
                return errorResult(BAD_REQUEST, "INVALID_REQUEST", "Body phải là mảng JSON các dòng kiểm kê");
            }
            StocktakeItemCountRequest[] itemsArray = objectMapper.treeToValue(body, StocktakeItemCountRequest[].class);
            Stocktake updated = stocktakeService.updateCountedItems(id, branchId, Arrays.asList(itemsArray));
            return ok(Json.toJson(updated));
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

    /**
     * POST /api/v1/inventory/stocktakes/:id/complete — Hoàn tất và cân bằng tồn kho.
     */
    public Result complete(Long id, Http.Request request) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            long branchId = InventoryBranchSupport.requireWriteBranch(request);
            long actorId = InventoryBranchSupport.actorId(request);
            JsonNode body = request.body().asJson();
            StocktakeCompleteRequest req = (body != null && !body.isNull())
                    ? objectMapper.treeToValue(body, StocktakeCompleteRequest.class)
                    : new StocktakeCompleteRequest();
            InventoryBranchSupport.verifyBodyActor(body, "completedBy", actorId);
            req.setCompletedBy(actorId);
            Stocktake completed = stocktakeService.completeStocktake(id, branchId, req, actorId);
            return ok(Json.toJson(completed));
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

    /**
     * BE-72: Chốt kiểm kê và trả về số liệu so sánh tồn sổ sách/thực tế.
     */
    public Result completeAndCompare(Long id, Http.Request request) {
        try {
            InventoryBranchSupport.context(request).requireRole("WH", "AD");
            long branchId = InventoryBranchSupport.requireWriteBranch(request);
            long actorId = InventoryBranchSupport.actorId(request);
            Optional<Stocktake> scoped = stocktakeService.getStocktakeById(id, branchId);
            if (scoped.isEmpty()) {
                return errorResult(NOT_FOUND, "NOT_FOUND", "Không tìm thấy phiếu kiểm kê #" + id);
            }
            JsonNode body = request.body().asJson();
            StocktakeCompleteRequest req = (body != null && !body.isNull())
                    ? objectMapper.treeToValue(body, StocktakeCompleteRequest.class)
                    : new StocktakeCompleteRequest();
            InventoryBranchSupport.verifyBodyActor(body, "completedBy", actorId);
            req.setCompletedBy(actorId);
            StocktakeComparisonResponse result = stocktakeService.completeAndCompare(id, req);
            return ok(Json.toJson(result));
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