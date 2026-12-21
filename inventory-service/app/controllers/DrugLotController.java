package controllers;

import java.util.Map;
import java.util.Optional;
import javax.inject.Inject;
import com.fasterxml.jackson.databind.JsonNode;
import models.druglot.DrugLotDto;
import models.common.ErrorResponse;
import models.common.PagedResponse;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import security.BranchContext;
import security.BranchContext.BranchContextException;
import services.DrugLotService;

/**
 * Controller xử lý các endpoint HTTP liên quan đến danh sách và chi tiết lô thuốc
 * theo chi nhánh hiện hành (Play Framework).
 */
public class DrugLotController extends Controller {

    // Dịch vụ nghiệp vụ lô thuốc.
    private final DrugLotService drugLotService;

    /**
     * Khởi tạo controller thông qua Dependency Injection.
     */
    @Inject
    public DrugLotController(DrugLotService drugLotService) {
        this.drugLotService = drugLotService;
    }

    /**
     * Lấy danh sách lô thuốc có lọc, phân trang và sắp xếp theo chi nhánh từ header X-Branch-Id.
     */
    public Result getLots(
            Http.Request request, Long drugId, String status, int page, int size, String sort) {
        return getLots(request, drugId, status, page, size, sort, null);
    }

    public Result getLots(
            Http.Request request, Long drugId, String status, int page, int size, String sort, Boolean blocked) {
        return getLots(request, drugId, status, page, size, sort, null, blocked);
    }

    public Result getLots(
            Http.Request request,
            Long drugId,
            String status,
            int page,
            int size,
            String sort,
            String keyword,
            Boolean blocked) {
        try {
            BranchContext context = InventoryBranchSupport.context(request);
            context.requireRole("WH", "AD");
            Long branchId = InventoryBranchSupport.readScope(request);
            PagedResponse data =
                    drugLotService.getLots(
                            branchId, drugId, status, page, size, sort, keyword, blocked);
            return InventoryBranchSupport.withRequestId(ok(Json.toJson(data)), request);
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (IllegalArgumentException ex) {
            return InventoryBranchSupport.withRequestId(badRequest(
                    Json.toJson(new ErrorResponse("INVALID_PARAMETER", ex.getMessage(), Map.of()))), request);
        } catch (Exception ex) {
            return InventoryBranchSupport.withRequestId(internalServerError(
                    Json.toJson(new ErrorResponse("INTERNAL_ERROR", ex.getMessage(), Map.of()))), request);
        }
    }

    public Result changeLotBlockedStatus(Http.Request request, Long id) {
        try {
            BranchContext context = InventoryBranchSupport.context(request);
            context.requireRole("WH", "AD");
            long branchId = InventoryBranchSupport.requireWriteBranch(request);
            JsonNode body = request.body().asJson();
            if (body == null || !body.isObject() || !body.has("blocked")
                    || !body.get("blocked").isBoolean()) {
                return InventoryBranchSupport.withRequestId(badRequest(
                        Json.toJson(new ErrorResponse(
                                "INVALID_PARAMETER",
                                "blocked phải là giá trị boolean",
                                Map.of()))), request);
            }
            Optional<DrugLotDto> updated = drugLotService.updateBlockedStatus(
                    id, branchId, body.get("blocked").booleanValue());
            if (updated.isEmpty()) {
                return InventoryBranchSupport.withRequestId(notFound(Json.toJson(new ErrorResponse(
                        "LOT_NOT_FOUND",
                        "Không tìm thấy lô thuốc tại chi nhánh hiện hành",
                        Map.of("lotId", id, "branchId", branchId)))), request);
            }
            return InventoryBranchSupport.withRequestId(ok(Json.toJson(updated.get())), request);
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (IllegalArgumentException ex) {
            return InventoryBranchSupport.withRequestId(badRequest(
                    Json.toJson(new ErrorResponse("INVALID_PARAMETER", ex.getMessage(), Map.of()))), request);
        } catch (Exception ex) {
            return InventoryBranchSupport.withRequestId(internalServerError(
                    Json.toJson(new ErrorResponse("INTERNAL_ERROR", ex.getMessage(), Map.of()))), request);
        }
    }

    /**
     * Lấy thông tin chi tiết của một lô thuốc theo ID trong phạm vi chi nhánh hiện hành.
     */
    public Result getLotDetail(Http.Request request, Long id) {
        try {
            BranchContext context = InventoryBranchSupport.context(request);
            context.requireRole("WH", "AD");
            Long branchId = InventoryBranchSupport.readScope(request);
            Optional<DrugLotDto> lot = drugLotService.getLotDetail(id, branchId);
            // Trả về 404 nếu không tìm thấy lô thuốc thuộc chi nhánh này.
            if (lot.isEmpty()) {
                Map<String, Object> details = branchId == null
                        ? Map.of("lotId", id)
                        : Map.of("lotId", id, "branchId", branchId);
                return InventoryBranchSupport.withRequestId(notFound(Json.toJson(new ErrorResponse(
                        "LOT_NOT_FOUND",
                        "Không tìm thấy lô thuốc tại chi nhánh hiện hành",
                        details))), request);
            }
            return InventoryBranchSupport.withRequestId(ok(Json.toJson(lot.get())), request);
        } catch (BranchContextException ex) {
            return InventoryBranchSupport.error(request, ex);
        } catch (Exception ex) {
            return InventoryBranchSupport.withRequestId(internalServerError(
                    Json.toJson(new ErrorResponse("INTERNAL_ERROR", ex.getMessage(), Map.of()))), request);
        }
    }
}