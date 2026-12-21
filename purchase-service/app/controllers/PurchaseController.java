package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import exception.PurchaseException;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import repository.PurchaseRepository;
import security.BranchContext;
import security.BranchContext.BranchContextException;
import service.PurchaseService;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.util.List;

@Singleton
public class PurchaseController extends Controller {
    private final PurchaseService service;

    @Inject
    public PurchaseController(PurchaseService service) {
        this.service = service;
    }

    public Result createPurchaseOrder(Http.Request request) {
        return execute(request, () -> {
            JsonNode body = request.body().asJson();
            int branchId = writeBranch(request, body);
            return okJson(purchaseOrderCreated(service.createPurchaseOrder(body, branchId, actorId(request))));
        });
    }

    public Result listPurchaseOrders(Http.Request request) {
        return execute(request, () -> {
            String keyword = queryString(request, "keyword");
            Integer supplierId = queryInt(request, "supplierId");
            String status = queryString(request, "status");
            List<PurchaseRepository.PurchaseRow> rows = service.listOrders(
                    keyword, supplierId, status, readScope(request));
            ArrayNode data = Json.newArray();
            for (PurchaseRepository.PurchaseRow row : rows) data.add(purchaseOrderJson(row));
            return ok((JsonNode) Json.newObject().put("success", true).set("data", data));
        });
    }

    public Result lowStockRecommendations(Http.Request request) {
        return execute(request, () -> {
            int branchId = BranchContext.from(request).requireBranchForWrite();
            ArrayNode data = Json.newArray();
            for (PurchaseRepository.LowStockSuggestionRow row : service.getLowStockSuggestions(branchId)) {
                data.add(Json.newObject().put("branchId", row.branchId).put("drugId", row.drugId)
                        .put("drugName", row.drugName).put("availableQuantity", row.availableQuantity)
                        .put("minimumStock", row.minimumStock));
            }
            return ok((JsonNode) Json.newObject().put("success", true).set("data", data));
        });
    }

    public Result getPurchaseOrder(Http.Request request, long id) {
        return execute(request, () -> ok((JsonNode) Json.newObject().put("success", true)
                .set("data", purchaseOrderJson(service.getPurchaseOrder(id, readScope(request))))));
    }

    public Result getPurchaseOrderDetails(Http.Request request, long id) {
        return execute(request, () -> {
            Integer branchScope = readScope(request);
            ArrayNode data = Json.newArray();
            for (PurchaseRepository.DetailRow row : service.getPurchaseOrderDetails(id, branchScope)) {
                data.add(orderDetailJson(row));
            }
            return ok((JsonNode) Json.newObject().put("success", true).set("data", data));
        });
    }

    public Result addPurchaseOrderDetail(Http.Request request, long id) {
        return execute(request, () -> {
            int branchId = writeBranch(request, request.body().asJson());
            long detailId = service.addPurchaseOrderDetail(id, request.body().asJson(), branchId);
            return ok((JsonNode) Json.newObject().put("success", true).set("data",
                    Json.newObject().put("purchaseOrderId", id).put("purchaseOrderDetailId", detailId)));
        });
    }

    public Result updatePurchaseOrderDetail(Http.Request request, long id, long detailId) {
        return execute(request, () -> {
            int branchId = writeBranch(request, request.body().asJson());
            service.updatePurchaseOrderDetail(id, detailId, request.body().asJson(), branchId);
            return ok((JsonNode) Json.newObject().put("success", true).put("message", "Purchase order detail updated"));
        });
    }

    public Result deletePurchaseOrderDetail(Http.Request request, long id, long detailId) {
        return execute(request, () -> {
            int branchId = requiredWriteBranch(request);
            service.deletePurchaseOrderDetail(id, detailId, branchId);
            return ok((JsonNode) Json.newObject().put("success", true).put("message", "Purchase order detail deleted"));
        });
    }

    public Result updatePurchaseOrder(Http.Request request, long id) {
        return execute(request, () -> {
            int branchId = writeBranch(request, request.body().asJson());
            service.updatePurchaseOrder(id, request.body().asJson(), branchId);
            return ok((JsonNode) Json.newObject().put("success", true)
                    .set("data", purchaseOrderJson(service.getPurchaseOrder(id, branchId))));
        });
    }

    public Result cancelPurchaseOrder(Http.Request request, long id) {
        return execute(request, () -> {
            int branchId = requiredWriteBranch(request);
            service.cancelPurchaseOrder(id, branchId);
            return ok((JsonNode) Json.newObject().put("success", true).put("message", "Purchase order cancelled"));
        });
    }

    public Result createReceipt(Http.Request request) {
        return execute(request, () -> {
            JsonNode body = request.body().asJson();
            int branchId = writeBranch(request, body);
            return okJson(receiptCreated(service.createReceipt(body, branchId, actorId(request))));
        });
    }

    public Result listReceipts(Http.Request request) {
        return execute(request, () -> {
            String fromDate = queryString(request, "fromDate");
            String toDate = queryString(request, "toDate");
            Integer supplierId = queryInt(request, "supplierId");
            String status = queryString(request, "status");
            ArrayNode data = Json.newArray();
            for (PurchaseRepository.ReceiptRow row : service.searchReceipts(
                    fromDate, toDate, supplierId, status, readScope(request))) {
                data.add(receiptJson(row));
            }
            return ok((JsonNode) Json.newObject().put("success", true).set("data", data));
        });
    }

    public Result getReceipt(Http.Request request, long id) {
        return execute(request, () -> {
            Integer branchScope = readScope(request);
            PurchaseRepository.ReceiptRow row = service.getReceipt(id, branchScope);
            ObjectNode data = receiptJson(row);
            data.set("details", receiptDetailsArray(id, branchScope));
            return ok((JsonNode) Json.newObject().put("success", true).set("data", data));
        });
    }

    public Result updateReceipt(Http.Request request, long id) {
        return execute(request, () -> {
            int branchId = writeBranch(request, request.body().asJson());
            service.updateReceipt(id, request.body().asJson(), branchId);
            return ok((JsonNode) Json.newObject().put("success", true)
                    .set("data", receiptJson(service.getReceipt(id, branchId))));
        });
    }

    public Result deleteReceipt(Http.Request request, long id) {
        return execute(request, () -> {
            int branchId = requiredWriteBranch(request);
            service.deleteReceipt(id, branchId);
            return ok((JsonNode) Json.newObject().put("success", true)
                    .put("message", "Purchase receipt deleted"));
        });
    }

    public Result getReceiptDetails(Http.Request request, long receiptId) {
        return execute(request, () -> {
            Integer branchScope = readScope(request);
            return ok((JsonNode) Json.newObject().put("success", true)
                    .set("data", receiptDetailsArray(receiptId, branchScope)));
        });
    }

    public Result addReceiptDetail(Http.Request request, long receiptId) {
        return execute(request, () -> {
            int branchId = writeBranch(request, request.body().asJson());
            return okJson(receiptDetailCreated(receiptId,
                    service.addReceiptDetail(receiptId, request.body().asJson(), branchId)));
        });
    }

    public Result updateReceiptDetail(Http.Request request, long receiptId, long detailId) {
        return execute(request, () -> {
            int branchId = writeBranch(request, request.body().asJson());
            service.updateReceiptDetail(receiptId, detailId, request.body().asJson(), branchId);
            return ok((JsonNode) Json.newObject().put("success", true).put("message", "Receipt detail updated"));
        });
    }

    public Result deleteReceiptDetail(Http.Request request, long receiptId, long detailId) {
        return execute(request, () -> {
            int branchId = requiredWriteBranch(request);
            service.deleteReceiptDetail(receiptId, detailId, branchId);
            return ok((JsonNode) Json.newObject().put("success", true).put("message", "Receipt detail deleted"));
        });
    }

    public Result transitionReceipt(Http.Request request, long id) {
        return execute(request, () -> {
            int branchId = writeBranch(request, request.body().asJson());
            service.transitionReceipt(id, request.body().asJson(), branchId, actorId(request));
            return ok((JsonNode) Json.newObject().put("success", true)
                    .set("data", receiptJson(service.getReceipt(id, branchId))));
        });
    }

    public Result createSupplierReturn(Http.Request request) {
        return execute(request, () -> {
            JsonNode body = request.body().asJson();
            int branchId = writeBranch(request, body);
            return okJson(supplierReturnCreated(service.createSupplierReturn(body, branchId, actorId(request))));
        });
    }

    public Result listSupplierReturns(Http.Request request) {
        return execute(request, () -> {
            Integer supplierId = queryInt(request, "supplierId");
            String status = queryString(request, "status");
            ArrayNode data = Json.newArray();
            for (PurchaseRepository.ReturnRow row : service.listSupplierReturns(
                    supplierId, status, readScope(request))) data.add(supplierReturnJson(row));
            return ok((JsonNode) Json.newObject().put("success", true).set("data", data));
        });
    }

    public Result getSupplierReturn(Http.Request request, long id) {
        return execute(request, () -> ok((JsonNode) Json.newObject().put("success", true)
                .set("data", supplierReturnJson(service.getSupplierReturn(id, readScope(request))))));
    }

    public Result getSupplierReturnDetails(Http.Request request, long id) {
        return execute(request, () -> {
            Integer branchScope = readScope(request);
            ArrayNode data = Json.newArray();
            for (PurchaseRepository.ReturnDetailRow row : service.getSupplierReturnDetails(id, branchScope)) {
                data.add(supplierReturnDetailJson(row));
            }
            return ok((JsonNode) Json.newObject().put("success", true).set("data", data));
        });
    }

    public Result confirmSupplierReturn(Http.Request request, long id) {
        return execute(request, () -> {
            int branchId = writeBranch(request, request.body().asJson());
            service.confirmSupplierReturn(id, request.body().asJson(), branchId, actorId(request));
            return ok((JsonNode) Json.newObject().put("success", true)
                    .set("data", supplierReturnJson(service.getSupplierReturn(id, branchId))));
        });
    }

    public Result cancelSupplierReturn(Http.Request request, long id) {
        return execute(request, () -> {
            int branchId = requiredWriteBranch(request);
            service.cancelSupplierReturn(id, branchId);
            return ok((JsonNode) Json.newObject().put("success", true).put("message", "Supplier return cancelled"));
        });
    }

    public Result markSupplierReturnShipped(Http.Request request, long id) {
        return execute(request, () -> {
            int branchId = requiredWriteBranch(request);
            service.markSupplierReturnShipped(id, branchId);
            return ok((JsonNode) Json.newObject().put("success", true)
                    .set("data", supplierReturnJson(service.getSupplierReturn(id, branchId))));
        });
    }

    public Result completeSupplierReturn(Http.Request request, long id) {
        return execute(request, () -> {
            int branchId = requiredWriteBranch(request);
            service.completeSupplierReturn(id, branchId);
            return ok((JsonNode) Json.newObject().put("success", true)
                    .set("data", supplierReturnJson(service.getSupplierReturn(id, branchId))));
        });
    }

    public Result createSupplierPayment(Http.Request request) {
        return execute(request, () -> {
            JsonNode body = request.body().asJson();
            int branchId = writeBranch(request, body);
            return okJson(supplierPaymentCreated(service.createSupplierPayment(body, branchId, actorId(request))));
        });
    }

    public Result listSupplierPayments(Http.Request request) {
        return execute(request, () -> {
            Integer supplierId = queryInt(request, "supplierId");
            ArrayNode data = Json.newArray();
            for (PurchaseRepository.PaymentRow row : service.listSupplierPayments(
                    supplierId, readScope(request))) data.add(paymentJson(row));
            return ok((JsonNode) Json.newObject().put("success", true).set("data", data));
        });
    }

    public Result getSupplierPayment(Http.Request request, long id) {
        return execute(request, () -> ok((JsonNode) Json.newObject().put("success", true)
                .set("data", paymentJson(service.getSupplierPayment(id, readScope(request))))));
    }

    public Result approveSupplierPayment(Http.Request request, long id) {
        return execute(request, () -> {
            int branchId = requiredWriteBranch(request);
            service.transitionSupplierPayment(id, branchId, "APPROVED");
            return ok((JsonNode) Json.newObject().put("success", true)
                    .set("data", paymentJson(service.getSupplierPayment(id, branchId))));
        });
    }

    public Result cancelSupplierPayment(Http.Request request, long id) {
        return execute(request, () -> {
            int branchId = requiredWriteBranch(request);
            service.transitionSupplierPayment(id, branchId, "CANCELLED");
            return ok((JsonNode) Json.newObject().put("success", true)
                    .set("data", paymentJson(service.getSupplierPayment(id, branchId))));
        });
    }

    public Result markSupplierPaymentPaid(Http.Request request, long id) {
        return execute(request, () -> {
            int branchId = requiredWriteBranch(request);
            service.transitionSupplierPayment(id, branchId, "PAID");
            return ok((JsonNode) Json.newObject().put("success", true)
                    .set("data", paymentJson(service.getSupplierPayment(id, branchId))));
        });
    }

    public Result getSupplierDebt(Http.Request request, int supplierId) {
        return execute(request, () -> ok((JsonNode) Json.newObject().put("success", true)
                .put("supplierId", supplierId)
                .set("debt", Json.mapper().valueToTree(service.getSupplierDebt(supplierId, readScope(request))))));
    }

    private ArrayNode receiptDetailsArray(long receiptId, Integer branchScope) {
        ArrayNode data = Json.newArray();
        for (PurchaseRepository.ReceiptDetailRow row : service.getReceiptDetails(receiptId, branchScope)) {
            data.add(receiptDetailJson(row));
        }
        return data;
    }

    private ObjectNode purchaseOrderCreated(long id) {
        return Json.newObject().put("purchaseOrderId", id);
    }

    private ObjectNode receiptCreated(long id) {
        return Json.newObject().put("purchaseReceiptId", id);
    }

    private ObjectNode receiptDetailCreated(long receiptId, long detailId) {
        return Json.newObject().put("purchaseReceiptId", receiptId).put("purchaseReceiptDetailId", detailId);
    }

    private ObjectNode supplierReturnCreated(long id) {
        return Json.newObject().put("supplierReturnId", id);
    }

    private ObjectNode supplierPaymentCreated(long id) {
        return Json.newObject().put("supplierPaymentId", id);
    }

    private ObjectNode purchaseOrderJson(PurchaseRepository.PurchaseRow row) {
        return Json.newObject().put("purchaseOrderId", row.id).put("orderCode", row.code)
                .put("supplierId", row.supplierId).put("branchId", row.branchId)
                .put("createdBy", row.createdBy).put("orderDate", row.orderDate.toInstant().toString())
                .put("status", row.status).put("note", row.note);
    }

    private ObjectNode orderDetailJson(PurchaseRepository.DetailRow row) {
        return Json.newObject().put("purchaseOrderDetailId", row.id).put("purchaseOrderId", row.purchaseOrderId)
                .put("drugId", row.drugId).put("quantity", row.quantity).put("expectedUnitCost", row.unitCost);
    }

    private ObjectNode supplierReturnDetailJson(PurchaseRepository.ReturnDetailRow row) {
        return Json.newObject().put("supplierReturnDetailId", row.id).put("supplierReturnId", row.returnId)
                .put("lotId", row.lotId).put("quantity", row.quantity).put("unitCost", row.unitCost);
    }

    private ObjectNode receiptJson(PurchaseRepository.ReceiptRow row) {
        ObjectNode json = Json.newObject().put("purchaseReceiptId", row.id).put("receiptCode", row.code);
        if (row.purchaseOrderId != null) json.put("purchaseOrderId", row.purchaseOrderId);
        if (row.approvedBy != null) json.put("approvedBy", row.approvedBy);
        return json.put("supplierId", row.supplierId).put("branchId", row.branchId)
                .put("createdBy", row.createdBy).put("receiptDate", row.receiptDate.toInstant().toString())
                .put("status", row.status).put("totalAmount", row.totalAmount).put("note", row.note);
    }

    private ObjectNode receiptDetailJson(PurchaseRepository.ReceiptDetailRow row) {
        return Json.newObject().put("purchaseReceiptDetailId", row.id).put("purchaseReceiptId", row.receiptId)
                .put("drugId", row.drugId).put("lotNumber", row.lotNumber)
                .put("expiryDate", row.expiryDate.toLocalDate().toString())
                .put("manufactureDate", row.manufactureDate == null ? null : row.manufactureDate.toLocalDate().toString())
                .put("quantity", row.quantity).put("unitCost", row.unitCost);
    }

    private ObjectNode supplierReturnJson(PurchaseRepository.ReturnRow row) {
        return Json.newObject().put("supplierReturnId", row.id).put("returnCode", row.code)
                .put("supplierId", row.supplierId).put("branchId", row.branchId).put("createdBy", row.createdBy)
                .put("returnDate", row.returnDate.toInstant().toString()).put("status", row.status).put("reason", row.reason);
    }

    private ObjectNode paymentJson(PurchaseRepository.PaymentRow row) {
        ObjectNode json = Json.newObject().put("supplierPaymentId", row.id).put("paymentCode", row.code)
                .put("supplierId", row.supplierId).put("paidBy", row.paidBy)
                .put("paymentDate", row.paymentDate.toInstant().toString())
                .put("amount", row.amount).put("paymentMethod", row.paymentMethod)
                .put("status", row.status).put("note", row.note);
        if (row.branchId != null) json.put("branchId", row.branchId);
        return json;
    }

    private Result okJson(ObjectNode data) {
        return ok((JsonNode) Json.newObject().put("success", true).set("data", data));
    }

    private String queryString(Http.Request request, String name) {
        return request.queryString(name).orElse(null);
    }

    private Integer queryInt(Http.Request request, String name) {
        try {
            String value = queryString(request, name);
            return value == null ? null : Integer.valueOf(value);
        } catch (NumberFormatException e) {
            throw new PurchaseException(400, name + " must be an integer");
        }
    }

    private Integer readScope(Http.Request request) {
        return BranchContext.from(request).readScope();
    }

    private int requiredWriteBranch(Http.Request request) {
        return BranchContext.from(request).requireBranchForWrite();
    }

    private int actorId(Http.Request request) {
        return BranchContext.from(request).userId();
    }

    private int writeBranch(Http.Request request, JsonNode body) {
        Integer bodyBranch = null;
        if (body != null && body.has("branchId") && !body.get("branchId").isNull()) {
            JsonNode value = body.get("branchId");
            if (!value.isIntegralNumber() || !value.canConvertToInt() || value.asInt() < 1) {
                throw new BranchContextException(
                        Http.Status.BAD_REQUEST,
                        "INVALID_BRANCH_ID",
                        "body branchId must be a positive integer");
            }
            bodyBranch = value.asInt();
        }
        return BranchContext.from(request).requireBodyBranch(bodyBranch);
    }

    private Result execute(Http.Request request, CheckedSupplier<Result> action) {
        try {
            return action.get();
        } catch (BranchContextException e) {
            return BranchContext.error(request, e);
        } catch (PurchaseException e) {
            ObjectNode error = Json.newObject().put("success", false).put("error", e.getMessage());
            return status(e.getStatus(), error);
        } catch (RuntimeException e) {
            ObjectNode error = Json.newObject().put("success", false).put("error", "Unexpected server error");
            return internalServerError(error);
        }
    }

    @FunctionalInterface
    private interface CheckedSupplier<T> {
        T get();
    }
}
