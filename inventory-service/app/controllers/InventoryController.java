package controllers;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import models.stockByLot.StockLot;
import models.stockByLot.BranchDrugStock;
import play.libs.Json;
import play.Logger;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import security.BranchContext;
import security.BranchContext.BranchContextException;
import services.InventoryService;

import javax.inject.Inject;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Controller cung cấp endpoint REST API tra cứu tồn kho theo lô (Stock By Lot - BE-28):
 * - GET /api/inventory/lots?keyword=...
 * - GET /api/inventory/lots/:medicineId
 */
public class InventoryController extends Controller {

    private final InventoryService inventoryService;

    @Inject
    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    /**
     * GET /api/inventory/lots
     * Trả về danh sách các lô thuốc kèm tổng số lượng tồn cộng dồn.
     */
    public Result getStockByLots(Http.Request request, String keyword) {
        try {
            BranchContext context = InventoryBranchSupport.context(request);
            context.requireRole("WH", "AD");
            Long branchScope = InventoryBranchSupport.readScope(request);
            List<StockLot> lots = inventoryService.getStockByLots(keyword, branchScope);
            BigDecimal totalQuantity = inventoryService.calculateTotalQuantity(lots);

            ArrayNode lotsArray = Json.newArray();
            for (StockLot lot : lots) {
                lotsArray.add(toLotJson(lot));
            }

            ObjectNode response = Json.newObject();
            response.put("status", "success");
            response.put("lotCount", lots.size());
            response.put("totalQuantity", totalQuantity);
            response.set("lots", lotsArray);

            return ok(response);
        } catch (BranchContextException e) {
            return InventoryBranchSupport.error(request, e);
        } catch (Exception e) {
            ObjectNode error = Json.newObject();
            error.put("status", "error");
            error.put("message", "Failed to fetch stock by lot");
            return internalServerError(error);
        }
    }

    /**
     * GET /api/inventory/lots/:medicineId
     * Trả về danh sách các lô tồn kho thuộc một loại thuốc.
     */
    public Result getStockByMedicineId(Http.Request request, String medicineId) {
        try {
            BranchContext context = InventoryBranchSupport.context(request);
            context.requireRole("WH", "AD");
            Long branchScope = InventoryBranchSupport.readScope(request);
            if (medicineId == null || medicineId.trim().isEmpty()) {
                ObjectNode badReq = Json.newObject();
                badReq.put("status", "error");
                badReq.put("message", "Medicine ID is required");
                return badRequest(badReq);
            }
            List<StockLot> lots = inventoryService.getStockByMedicineId(medicineId, branchScope);
            if (lots.isEmpty()) {
                ObjectNode notFound = Json.newObject();
                notFound.put("status", "error");
                notFound.put("message", "No stock lots found for medicine ID");
                return notFound(notFound);
            }

            ArrayNode lotsArray = Json.newArray();
            for (StockLot lot : lots) {
                lotsArray.add(toLotJson(lot));
            }

            ObjectNode dataNode = Json.newObject();
            dataNode.put("medicineId", lots.get(0).getMedicineId());
            dataNode.put("medicineName", lots.get(0).getMedicineName());
            dataNode.put("unit", lots.get(0).getUnit());
            dataNode.put("totalQuantity", inventoryService.calculateTotalQuantity(lots));
            dataNode.put("lotCount", lots.size());
            dataNode.set("lots", lotsArray);

            ObjectNode response = Json.newObject();
            response.put("status", "success");
            response.set("data", dataNode);

            return ok(response);
        } catch (BranchContextException e) {
            return InventoryBranchSupport.error(request, e);
        } catch (Exception e) {
            ObjectNode error = Json.newObject();
            error.put("status", "error");
            error.put("message", "Failed to fetch medicine stock lots");
            return internalServerError(error);
        }
    }

    /**
     * Tra cứu tổng lượng tồn của thuốc tại chi nhánh được chọn.
     * Khác với API theo lô, response này không cung cấp thông tin từng lô.
     */
    public Result getBranchDrugStock(Http.Request request, Long branchId, Long drugId) {
        try {
            BranchContext context = InventoryBranchSupport.context(request);
            context.requireRole("AD", "WH", "SP");
            if (branchId == null || branchId < 1 || branchId > Integer.MAX_VALUE
                    || drugId == null || drugId < 1 || drugId > Integer.MAX_VALUE) {
                return InventoryBranchSupport.withRequestId(
                        badRequest(Json.toJson(new models.common.ErrorResponse(
                                "INVALID_PARAMETER",
                                "branchId and drugId must be positive integers",
                                Map.of()))),
                        request);
            }
            Optional<BranchDrugStock> stock = inventoryService.getBranchDrugStock(branchId, drugId);
            if (stock.isEmpty()) {
                return InventoryBranchSupport.withRequestId(
                        notFound(Json.toJson(new models.common.ErrorResponse(
                                "STOCK_LOOKUP_NOT_FOUND",
                                "Active branch or drug was not found",
                                Map.of("branchId", branchId, "drugId", drugId)))),
                        request);
            }
            return InventoryBranchSupport.withRequestId(ok(Json.toJson(stock.get())), request);
        } catch (BranchContextException exception) {
            return InventoryBranchSupport.error(request, exception);
        } catch (Exception exception) {
            Logger.error("Inventory cross-branch stock lookup failed", exception);
            ObjectNode error = Json.newObject();
            error.put("code", "INTERNAL_ERROR");
            error.put("message", "Could not read cross-branch stock");
            return InventoryBranchSupport.withRequestId(internalServerError(error), request);
        }
    }

    /**
     * Chuyển đổi đối tượng {@link StockLot} sang JSON trả về cho client.
     */
    private ObjectNode toLotJson(StockLot lot) {
        LocalDate today = LocalDate.now();
        ObjectNode node = Json.newObject();
        node.put("lotNumber", lot.getLotNumber());
        node.put("medicineId", lot.getMedicineId());
        node.put("medicineName", lot.getMedicineName());
        node.put("unit", lot.getUnit());
        node.put("quantity", lot.getQuantity());
        node.put("minStockThreshold", lot.getMinStockThreshold());
        node.put("lowStock", lot.isLowStock());
        node.put("expiryDate", lot.getExpiryDate() != null ? lot.getExpiryDate().toString() : null);
        node.put("expired", lot.isExpired(today));
        node.put("updatedAt", lot.getUpdatedAt() != null ? lot.getUpdatedAt().toString() : null);
        return node;
    }
}