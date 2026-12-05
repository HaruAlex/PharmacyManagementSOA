package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import db.PurchaseInventoryRepository;
import play.Logger;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

@Singleton
public class InternalPurchaseController extends Controller {
    private final PurchaseInventoryRepository repository;

    @Inject
    public InternalPurchaseController(PurchaseInventoryRepository repository) {
        this.repository = repository;
    }

    public Result getLot(long id) {
        try {
            PurchaseInventoryRepository.Lot lot = repository.getLot(id);
            if (lot == null) return notFound(Json.newObject().put("error", "Lot not found"));
            ObjectNode data = Json.newObject().put("lotId", lot.id).put("branchId", lot.branchId)
                    .put("drugId", lot.drugId).put("lotNumber", lot.lotNumber);
            if (lot.purchaseReceiptDetailId != null) data.put("purchaseReceiptDetailId", lot.purchaseReceiptDetailId);
            if (lot.manufactureDate != null) data.put("manufactureDate", lot.manufactureDate.toString());
            if (lot.expiryDate != null) data.put("expiryDate", lot.expiryDate.toString());
            if (lot.unitCost != null) data.put("unitCost", lot.unitCost);
            return ok((JsonNode) Json.newObject().set("data", data));
        } catch (SQLException e) {
            Logger.error("Failed to load inventory lot " + id, e);
            return internalServerError(Json.newObject().put("error", "Unable to load lot"));
        }
    }

    public Result receivePurchaseReceipt(Http.Request request, long receiptId) {
        JsonNode body = request.body().asJson();
        if (body == null) return badRequest(Json.newObject().put("error", "Missing JSON body"));
        try {
            int branchId = requiredInt(body, "branchId");
            int actor = requiredInt(body, "createdBy");
            JsonNode details = body.get("details");
            if (details == null || !details.isArray() || details.isEmpty()) {
                return badRequest(Json.newObject().put("error", "Receipt details must not be empty"));
            }
            List<PurchaseInventoryRepository.ReceiptLot> lots = parseReceiptLots((ArrayNode) details);
            repository.receivePurchaseReceipt(receiptId, branchId, actor, lots);
            return ok(Json.newObject().put("success", true));
        } catch (IllegalArgumentException e) {
            return badRequest(Json.newObject().put("error", e.getMessage()));
        } catch (SQLException e) {
            Logger.error("Failed to apply purchase receipt inventory movement " + receiptId, e);
            return sqlError(e);
        }
    }

    public Result confirmSupplierReturn(Http.Request request, long returnId) {
        JsonNode body = request.body().asJson();
        if (body == null) return badRequest(Json.newObject().put("error", "Missing JSON body"));
        try {
            int branchId = requiredInt(body, "branchId");
            int actor = requiredInt(body, "createdBy");
            JsonNode details = body.get("details");
            if (details == null || !details.isArray() || details.isEmpty()) {
                return badRequest(Json.newObject().put("error", "Return details must not be empty"));
            }
            List<PurchaseInventoryRepository.ReturnLot> lots = parseReturnLots((ArrayNode) details);
            repository.confirmSupplierReturn(returnId, branchId, actor, lots);
            return ok(Json.newObject().put("success", true));
        } catch (IllegalArgumentException e) {
            return badRequest(Json.newObject().put("error", e.getMessage()));
        } catch (SQLException e) {
            Logger.error("Failed to apply supplier return inventory movement " + returnId, e);
            return sqlError(e);
        }
    }

    private List<PurchaseInventoryRepository.ReceiptLot> parseReceiptLots(ArrayNode details) {
        List<PurchaseInventoryRepository.ReceiptLot> lots = new ArrayList<>();
        for (JsonNode detail : details) {
            PurchaseInventoryRepository.ReceiptLot lot = new PurchaseInventoryRepository.ReceiptLot();
            lot.purchaseReceiptDetailId = requiredLong(detail, "purchaseReceiptDetailId");
            lot.drugId = requiredInt(detail, "drugId");
            lot.lotNumber = requiredText(detail, "lotNumber");
            lot.expiryDate = Date.valueOf(requiredText(detail, "expiryDate"));
            lot.manufactureDate = detail.hasNonNull("manufactureDate")
                    ? Date.valueOf(detail.get("manufactureDate").asText()) : null;
            lot.quantity = requiredDecimal(detail, "quantity");
            lot.unitCost = requiredDecimal(detail, "unitCost");
            if (lot.quantity.signum() <= 0 || lot.unitCost.signum() < 0) {
                throw new IllegalArgumentException("Invalid receipt quantity or unit cost");
            }
            lots.add(lot);
        }
        return lots;
    }

    private List<PurchaseInventoryRepository.ReturnLot> parseReturnLots(ArrayNode details) {
        List<PurchaseInventoryRepository.ReturnLot> lots = new ArrayList<>();
        for (JsonNode detail : details) {
            PurchaseInventoryRepository.ReturnLot lot = new PurchaseInventoryRepository.ReturnLot();
            lot.lotId = requiredLong(detail, "lotId");
            lot.quantity = requiredDecimal(detail, "quantity");
            lot.unitCost = requiredDecimal(detail, "unitCost");
            if (lot.quantity.signum() <= 0 || lot.unitCost.signum() < 0) {
                throw new IllegalArgumentException("Invalid return quantity or unit cost");
            }
            lots.add(lot);
        }
        return lots;
    }

    private int requiredInt(JsonNode body, String field) {
        JsonNode value = body.get(field);
        if (value == null || !value.canConvertToInt()) throw new IllegalArgumentException(field + " must be an integer");
        return value.asInt();
    }

    private long requiredLong(JsonNode body, String field) {
        JsonNode value = body.get(field);
        if (value == null || !value.canConvertToLong()) throw new IllegalArgumentException(field + " must be an integer");
        return value.asLong();
    }

    private String requiredText(JsonNode body, String field) {
        JsonNode value = body.get(field);
        if (value == null || !value.isTextual() || value.asText().isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value.asText();
    }

    private BigDecimal requiredDecimal(JsonNode body, String field) {
        JsonNode value = body.get(field);
        if (value == null || !value.isNumber()) throw new IllegalArgumentException(field + " must be numeric");
        return value.decimalValue();
    }

    private Result sqlError(SQLException error) {
        if (error.getSQLState() != null && error.getSQLState().startsWith("23")) {
            return status(409, Json.newObject().put("error", error.getMessage()));
        }
        return internalServerError(Json.newObject().put("error", "Inventory operation failed"));
    }
}
