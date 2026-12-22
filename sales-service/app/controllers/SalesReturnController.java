package controllers;

import com.fasterxml.jackson.databind.JsonNode;
import models.SalesReturn;
import models.SalesReturnDetail;
import play.libs.Json;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import services.SalesReturnService;
import security.BranchContext;
import security.BranchContext.BranchContextException;
import security.SalesBranchSupport;

import javax.inject.Inject;
import java.util.*;

import static play.mvc.Results.*;

/**
 * SalesReturnController - REST API cho quản lý phiếu trả hàng
 * 
 * Base Path: /api/v1/sales/returns
 * 
 * Endpoints:
 * - POST /create - Lập phiếu trả mới
 * - GET /:id - Lấy phiếu trả theo ID
 * - GET /by-code/:code - Lấy phiếu trả theo mã
 * - POST /:id/approve - Duyệt phiếu trả
 * - POST /:id/cancel - Hủy phiếu trả
 * - DELETE /:id - Xóa phiếu trả
 * - GET /by-invoice/:invoiceId - Lấy phiếu trả của hóa đơn
 * - GET /by-user/:userId - Lấy phiếu trả của user
 * - GET /draft/all - Lấy tất cả phiếu trả DRAFT
 * - GET /count/:invoiceId - Lấy số lượng phiếu trả
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class SalesReturnController extends Controller {
    
    private final SalesReturnService salesReturnService;
    
    @Inject
    public SalesReturnController(SalesReturnService salesReturnService) {
        this.salesReturnService = salesReturnService;
    }
    
    /**
     * POST /api/v1/sales/returns/create
     * 
     * Lập phiếu trả mới
     * 
     * Request Body:
     * {
     *   "returnCode": "TH-001",
     *   "invoiceId": 100,
     *   "createdBy": 1,
     *   "returnReasonCode": "DAMAGED",
     *   "note": "Hàng bị hỏng",
     *   "details": [{"invoiceDetailLotId": 123, "quantityBase": 2}]
     * }
     * 
     * Response: 201 Created
     */
    public Result createSalesReturn(Http.Request request) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            long branchId = SalesBranchSupport.requireWriteBranch(request);
            JsonNode json = request.body().asJson();
            
            if (json == null) {
                return badRequest("{\"error\": \"Invalid JSON\"}").as("application/json");
            }

            SalesBranchSupport.verifyBodyBranch(json, branchId);
            
            // Parse request
            String returnCode = json.has("returnCode") ? json.get("returnCode").asText() : null;
            Long invoiceId = json.has("invoiceId") ? json.get("invoiceId").asLong() : null;
            long createdBy = context.userId();
            SalesBranchSupport.verifyBodyActor(json, "createdBy", createdBy);
            String returnReasonCode = json.has("returnReasonCode") ? json.get("returnReasonCode").asText() : null;
            String note = json.has("note") ? json.get("note").asText() : null;
            
            // Create SalesReturn
            SalesReturn salesReturn = new SalesReturn();
            salesReturn.setReturnCode(returnCode);
            salesReturn.setInvoiceId(invoiceId);
            salesReturn.setCreatedBy(createdBy);
            salesReturn.setReturnReasonCode(returnReasonCode);
            salesReturn.setNote(note);
            JsonNode detailsNode = json.get("details");
            if (detailsNode == null || !detailsNode.isArray() || detailsNode.isEmpty()) {
                return badRequest("{\"error\": \"details must contain at least one return line\"}").as("application/json");
            }
            List<SalesReturnDetail> details = new ArrayList<>();
            for (JsonNode detailNode : detailsNode) {
                if (!detailNode.hasNonNull("invoiceDetailLotId") || !detailNode.get("invoiceDetailLotId").canConvertToLong()
                        || !detailNode.hasNonNull("quantityBase") || !detailNode.get("quantityBase").isNumber()) {
                    return badRequest("{\"error\": \"Each detail requires invoiceDetailLotId and numeric quantityBase\"}").as("application/json");
                }
                SalesReturnDetail detail = new SalesReturnDetail();
                detail.setInvoiceDetailLotId(detailNode.get("invoiceDetailLotId").asLong());
                detail.setQuantityBase(detailNode.get("quantityBase").decimalValue());
                details.add(detail);
            }
            salesReturn.setDetails(details);

            // Create via service
            SalesReturn created = salesReturnService.createSalesReturn(salesReturn, branchId);
            
            return created(toJson(created)).as("application/json");
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (IllegalArgumentException e) {
            return badRequest("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }

    public Result listSalesReturns(Http.Request request) {
        try {
            SalesBranchSupport.context(request).requireRole("SP", "AD");
            List<SalesReturn> returns = salesReturnService.getSalesReturns(
                    SalesBranchSupport.readScope(request));
            return ok(toJsonArray(returns)).as("application/json");
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }
    
    /**
     * GET /api/v1/sales/returns/:id
     * 
     * Lấy phiếu trả theo ID
     */
    public Result getSalesReturn(Http.Request request, Long id) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            Optional<SalesReturn> salesReturn = salesReturnService.getSalesReturnById(
                    id, SalesBranchSupport.readScope(request));
            
            if (!salesReturn.isPresent()) {
                return notFound("{\"error\": \"SalesReturn not found\"}").as("application/json");
            }

            return ok(toJson(salesReturn.get())).as("application/json");
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }

    public Result updateSalesReturn(Http.Request request, Long id) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            long branchId = SalesBranchSupport.requireWriteBranch(request);
            JsonNode json = request.body().asJson();
            if (json == null) return badRequest("{\"error\": \"Invalid JSON\"}").as("application/json");
            SalesBranchSupport.verifyBodyBranch(json, branchId);
            String reasonCode = json.has("returnReasonCode")
                    ? json.get("returnReasonCode").asText() : null;
            String note = json.has("note") ? json.get("note").asText() : null;
            SalesReturn updated = salesReturnService.updateSalesReturn(id, reasonCode, note, branchId);
            return ok(toJson(updated)).as("application/json");
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (IllegalArgumentException e) {
            return badRequest("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        } catch (IllegalStateException e) {
            return status(CONFLICT, "{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }

    public Result completeSalesReturn(Http.Request request, Long id) {
        try {
            SalesBranchSupport.context(request).requireRole("SP", "AD");
            long branchId = SalesBranchSupport.requireWriteBranch(request);
            SalesReturn completed = salesReturnService.completeSalesReturn(id, branchId);
            return ok(toJson(completed)).as("application/json");
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (IllegalArgumentException e) {
            return badRequest("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        } catch (IllegalStateException e) {
            return status(CONFLICT, "{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }
    
    /**
     * GET /api/v1/sales/returns/by-code/:code
     * 
     * Lấy phiếu trả theo mã phiếu
     */
    public Result getSalesReturnByCode(Http.Request request, String code) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            Optional<SalesReturn> salesReturn = salesReturnService.getSalesReturnByCode(
                    code, SalesBranchSupport.readScope(request));
            
            if (!salesReturn.isPresent()) {
                return notFound("{\"error\": \"SalesReturn not found with code: " + code + "\"}").as("application/json");
            }
            
            return ok(toJson(salesReturn.get())).as("application/json");
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }
    
    /**
     * POST /api/v1/sales/returns/:id/approve
     * 
     * Duyệt phiếu trả
     */
    public Result approveSalesReturn(Http.Request request, Long id) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            SalesReturn approved = salesReturnService.approveSalesReturn(
                    id, SalesBranchSupport.requireWriteBranch(request), request);
            
            return ok(toJson(approved)).as("application/json");
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (IllegalArgumentException e) {
            return badRequest("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        } catch (IllegalStateException e) {
            return status(409, "{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }
    
    /**
     * POST /api/v1/sales/returns/:id/cancel
     * 
     * Hủy phiếu trả
     */
    public Result cancelSalesReturn(Http.Request request, Long id) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            long branchId = SalesBranchSupport.requireWriteBranch(request);
            JsonNode json = request.body().asJson();
            SalesBranchSupport.verifyBodyBranch(json, branchId);
            String cancelReason = (json != null && json.has("cancelReason")) 
                ? json.get("cancelReason").asText() 
                : "Hủy theo yêu cầu";
            
            SalesReturn cancelled = salesReturnService.cancelSalesReturn(id, cancelReason, branchId);
            
            return ok(toJson(cancelled)).as("application/json");
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (IllegalArgumentException e) {
            return badRequest("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        } catch (IllegalStateException e) {
            return status(409, "{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }
    
    /**
     * DELETE /api/v1/sales/returns/:id
     * 
     * Xóa phiếu trả (chỉ được xóa phiếu DRAFT)
     */
    public Result deleteSalesReturn(Http.Request request, Long id) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            boolean deleted = salesReturnService.deleteSalesReturn(
                    id, SalesBranchSupport.requireWriteBranch(request));
            
            if (!deleted) {
                return notFound("{\"error\": \"SalesReturn not found\"}").as("application/json");
            }
            
            return noContent();
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (IllegalArgumentException e) {
            return badRequest("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        } catch (IllegalStateException e) {
            return status(409, "{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }
    
    /**
     * GET /api/v1/sales/returns/by-invoice/:invoiceId
     * 
     * Lấy tất cả phiếu trả của một hóa đơn
     */
    public Result getSalesReturnsByInvoiceId(Http.Request request, Long invoiceId) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            List<SalesReturn> salesReturns = salesReturnService.getSalesReturnsByInvoiceId(
                    invoiceId, SalesBranchSupport.readScope(request));
            
            return ok(toJsonArray(salesReturns)).as("application/json");
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }
    
    /**
     * GET /api/v1/sales/returns/by-user/:userId
     * 
     * Lấy tất cả phiếu trả của một user
     */
    public Result getSalesReturnsByUserId(Http.Request request, Long userId) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            if ("SP".equals(context.role()) && context.userId() != userId) {
                throw new BranchContextException(
                        Http.Status.FORBIDDEN, "USER_FORBIDDEN", "A salesperson can only view their own returns");
            }
            List<SalesReturn> salesReturns = salesReturnService.getSalesReturnsByUserId(
                    userId, SalesBranchSupport.readScope(request));
            
            return ok(toJsonArray(salesReturns)).as("application/json");
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }
    
    /**
     * GET /api/v1/sales/returns/draft/all
     * 
     * Lấy tất cả phiếu trả có status = DRAFT
     */
    public Result getDraftSalesReturns(Http.Request request) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            List<SalesReturn> draftReturns = salesReturnService.getDraftSalesReturns(
                    SalesBranchSupport.readScope(request));
            
            return ok(toJsonArray(draftReturns)).as("application/json");
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }
    
    /**
     * GET /api/v1/sales/returns/count/:invoiceId
     * 
     * Lấy số lượng phiếu trả của một hóa đơn
     */
    public Result getSalesReturnCount(Http.Request request, Long invoiceId) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            int count = salesReturnService.getSalesReturnCountByInvoiceId(
                    invoiceId, SalesBranchSupport.readScope(request));
            
            String json = "{\"invoiceId\": " + invoiceId + ", \"count\": " + count + "}";
            return ok(json).as("application/json");
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (IllegalArgumentException e) {
            return badRequest("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        } catch (Exception e) {
            return internalServerError("{\"error\": \"" + e.getMessage() + "\"}").as("application/json");
        }
    }
    
    // ========== Helper Methods ==========
    
    /**
     * Convert SalesReturn to JSON string
     */
    private String toJson(SalesReturn salesReturn) {
        com.fasterxml.jackson.databind.node.ObjectNode json = Json.newObject();
        json.put("salesReturnId", salesReturn.getSalesReturnId());
        json.put("returnCode", salesReturn.getReturnCode());
        json.put("invoiceId", salesReturn.getInvoiceId());
        json.put("createdBy", salesReturn.getCreatedBy());
        json.put("returnDate", salesReturn.getReturnDate().toString());
        json.put("status", salesReturn.getStatus().name());
        json.put("returnReasonCode", salesReturn.getReturnReasonCode());
        json.put("note", salesReturn.getNote());
        json.set("details", Json.toJson(salesReturn.getDetails()));
        return Json.stringify(json);
    }
    
    /**
     * Convert List<SalesReturn> to JSON string
     */
    private String toJsonArray(List<SalesReturn> salesReturns) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < salesReturns.size(); i++) {
            sb.append(toJson(salesReturns.get(i)));
            if (i < salesReturns.size() - 1) {
                sb.append(",");
            }
        }
        sb.append("]");
        return sb.toString();
    }
}
