package controllers;

import integration.audit.AuditLogClient;
import models.Invoice;
import models.Invoice.InvoiceStatus;
import services.InvoicePdfService;
import services.InvoiceService;
import play.mvc.Controller;
import play.mvc.Result;
import play.mvc.Http;
import play.libs.concurrent.HttpExecutionContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import play.libs.Json;
import security.BranchContext;
import security.BranchContext.BranchContextException;
import security.SalesBranchSupport;

import javax.inject.Inject;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;
import java.util.concurrent.ForkJoinPool;

/**
 * SalesInvoiceController - REST API endpoints cho Invoice (Hóa đơn)
 * 
 * Base Path: /api/v1/sales/invoices
 * 
 * Supports invoice lookup, draft continuation, promotion application, PDF export,
 * cancellation, returns eligibility, and invoice-based revenue queries.
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class SalesInvoiceController extends Controller {
    
    private final InvoiceService invoiceService;
    private final AuditLogClient auditLogClient;
    private final InvoicePdfService invoicePdfService;
    private final HttpExecutionContext httpExecutionContext;

    @Inject
    public SalesInvoiceController(
            InvoiceService invoiceService,
            AuditLogClient auditLogClient,
            InvoicePdfService invoicePdfService,
            HttpExecutionContext httpExecutionContext) {
        this.invoiceService = invoiceService;
        this.auditLogClient = auditLogClient;
        this.invoicePdfService = invoicePdfService;
        this.httpExecutionContext = httpExecutionContext;
    }

    public SalesInvoiceController(
            InvoiceService invoiceService, AuditLogClient auditLogClient, InvoicePdfService invoicePdfService) {
        this(invoiceService, auditLogClient, invoicePdfService, null);
    }

    public Result getDraftInvoices(Http.Request request) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            long branchId = SalesBranchSupport.requireWriteBranch(request);
            List<Invoice> invoices = invoiceService.getDraftInvoices((long) context.userId(), branchId);
            ArrayNode data = Json.newArray();
            for (Invoice invoice : invoices) {
                data.add(invoiceToJson(invoice));
            }

            return ok(data);
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (IllegalArgumentException e) {
            return badRequest(errorResponse(e.getMessage()));
        } catch (Exception e) {
            return internalServerError(errorResponse("Lỗi tải hóa đơn nháp: " + e.getMessage()));
        }
    }

    public Result getInvoices(Http.Request request) {
        try {
            SalesBranchSupport.context(request).requireRole("SP", "AD");
            Long branchScope = SalesBranchSupport.readScope(request);
            int page = parsePositiveQuery(request, "page", 1);
            int pageSize = parsePositiveQuery(request, "pageSize", 20);
            if (pageSize > 100) pageSize = 100;
            List<Invoice> invoices = invoiceService.getInvoices(page, pageSize, branchScope);
            ArrayNode items = Json.newArray();
            for (Invoice invoice : invoices) items.add(invoiceToJson(invoice));
            ObjectNode response = Json.newObject();
            response.put("success", true);
            response.put("page", page);
            response.put("pageSize", pageSize);
            response.put("total", invoices.size());
            response.set("items", items);
            return ok(response);
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (IllegalArgumentException e) {
            return badRequest(errorResponse(e.getMessage()));
        } catch (Exception e) {
            return internalServerError(errorResponse("Lỗi: " + e.getMessage()));
        }
    }

    public Result applyPromotion(Http.Request request, Long invoiceId) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            long branchId = SalesBranchSupport.requireWriteBranch(request);
            JsonNode body = request.body().asJson();
            if (body == null || !body.hasNonNull("promotionCode")
                    || !body.get("promotionCode").isTextual()) {
                return badRequest(errorResponse("promotionCode is required"));
            }
            Invoice invoice = invoiceService.applyPromotion(
                    invoiceId, branchId, body.get("promotionCode").asText());
            return ok(invoiceToJson(invoice));
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (IllegalArgumentException e) {
            return badRequest(errorResponse(e.getMessage()));
        } catch (Exception e) {
            return internalServerError(errorResponse("Lỗi áp dụng khuyến mãi: " + e.getMessage()));
        }
    }

    public CompletionStage<Result> completeInvoice(Http.Request request, Long invoiceId) {
        Executor executor = httpExecutionContext == null
                ? ForkJoinPool.commonPool() : httpExecutionContext.current();
        return CompletableFuture.supplyAsync(() -> completeInvoiceBlocking(request, invoiceId), executor);
    }

    private Result completeInvoiceBlocking(Http.Request request, Long invoiceId) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            long branchId = SalesBranchSupport.requireWriteBranch(request);
            JsonNode body = request.body().asJson();
            if (body == null || !body.hasNonNull("paymentMethod")
                    || !body.get("paymentMethod").isTextual()) {
                return badRequest(errorResponse("paymentMethod is required"));
            }

            Invoice.PaymentMethod paymentMethod = Invoice.PaymentMethod.valueOf(
                    body.get("paymentMethod").asText().trim().toUpperCase(java.util.Locale.ROOT));
            invoiceService.deductInvoiceStock(invoiceId, branchId, request, paymentMethod);
            Invoice completed = invoiceService.getInvoiceById(invoiceId, branchId)
                    .orElseThrow(() -> new IllegalStateException("Completed invoice could not be reloaded"));
            return ok(invoiceToJson(completed));
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (clients.InventoryClientException e) {
            play.Logger.warn("[BE-86] requestId=" + SalesBranchSupport.requestId(request)
                    + " invoiceId=" + invoiceId + " Inventory rejected completion with HTTP " + e.getStatusCode());
            ObjectNode response = inventoryErrorResponse(e);
            if (e.getStatusCode() >= 500) {
                response.put("code", "INVENTORY_UNAVAILABLE");
                response.put("message", "Hóa đơn đang được xử lý; vui lòng không thanh toán lại");
                ObjectNode details = response.withObject("details");
                details.put("invoiceId", invoiceId);
                details.put("status", "PROCESSING");
                return status(503, response);
            }
            return status(e.getStatusCode(), response);
        } catch (services.InventoryPendingException e) {
            ObjectNode response = errorResponse("INVENTORY_PENDING",
                    "Hóa đơn đang được đối soát; vui lòng không thanh toán lại");
            response.putObject("details").put("invoiceId", e.getInvoiceId());
            return status(503, response);
        } catch (services.InvoiceCompletionCancelledException e) {
            ObjectNode response = errorResponse("INVOICE_CANCELLED_AFTER_STOCK_RESTORE",
                    "Không thể hoàn tất hóa đơn; tồn kho đã được hoàn lại và hóa đơn đã hủy");
            response.putObject("details").put("invoiceId", e.getInvoiceId());
            return status(500, response);
        } catch (IllegalArgumentException e) {
            return badRequest(errorResponse(e.getMessage()));
        } catch (Exception e) {
            play.Logger.error("[BE-86] requestId=" + SalesBranchSupport.requestId(request)
                    + " invoiceId=" + invoiceId + " completion failed", e);
            return internalServerError(errorResponse("Lỗi hoàn tất hóa đơn"));
        }
    }

    // BE-82: Receipt confirmation is independent from stock completion; a payment method alone earns no points.
    public Result confirmPayment(Http.Request request, Long invoiceId) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            long branchId = SalesBranchSupport.requireWriteBranch(request);
            JsonNode body = request.body().asJson();
            if (body == null || !body.hasNonNull("amountPaid") || !body.get("amountPaid").isNumber()
                    || !body.hasNonNull("paymentMethod") || !body.get("paymentMethod").isTextual()) {
                return badRequest(errorResponse("amountPaid and paymentMethod are required"));
            }
            BigDecimal amountPaid;
            try {
                amountPaid = body.get("amountPaid").decimalValue()
                        .setScale(2, java.math.RoundingMode.UNNECESSARY);
            } catch (ArithmeticException e) {
                return badRequest(errorResponse("amountPaid must have at most two decimal places"));
            }
            Invoice.PaymentMethod paymentMethod = Invoice.PaymentMethod.valueOf(
                    body.get("paymentMethod").asText().trim().toUpperCase(java.util.Locale.ROOT));
            repositories.InvoiceRepository.PaymentConfirmation payment =
                    invoiceService.confirmPayment(invoiceId, branchId, amountPaid, paymentMethod);
            ObjectNode response = Json.newObject();
            response.put("success", true);
            response.put("invoiceId", payment.invoiceId);
            response.put("paymentStatus", "PAID");
            response.put("amountPaid", payment.amountPaid);
            response.put("paymentMethod", payment.paymentMethod.name());
            response.put("replayed", payment.replayed);
            return ok(response);
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (IllegalArgumentException e) {
            return badRequest(errorResponse(e.getMessage()));
        } catch (Exception e) {
            play.Logger.error("Failed to confirm payment for invoice " + invoiceId, e);
            return internalServerError(errorResponse("Lỗi xác nhận thanh toán hóa đơn"));
        }
    }

    public Result getInvoicePdf(Http.Request request, Long invoiceId) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            Optional<Invoice> invoice = invoiceService.getInvoiceById(
                    invoiceId, SalesBranchSupport.readScope(request));
            if (invoice.isEmpty()) {
                return notFound(errorResponse("Hóa đơn không tồn tại"));
            }
            if (invoice.get().getStatus() != InvoiceStatus.COMPLETED) {
                return status(409, errorResponse("Chỉ có thể xuất PDF cho hóa đơn đã hoàn tất"));
            }
            byte[] pdf = invoicePdfService.generate(invoice.get(), request);
            return ok(pdf).as("application/pdf")
                    .withHeader("Content-Disposition",
                            "inline; filename=\"invoice-" + invoice.get().getInvoiceCode() + ".pdf\"");
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (Exception e) {
            play.Logger.error("Failed to generate PDF for invoice " + invoiceId, e);
            return internalServerError(errorResponse("Lỗi xuất PDF hóa đơn"));
        }
    }
    
    /**
     * Endpoint 1: GET /:invoiceId
     * Lấy hóa đơn theo ID
     */
    public Result getInvoiceById(Http.Request request, Long invoiceId) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            Optional<Invoice> invoice = invoiceService.getInvoiceById(
                    invoiceId, SalesBranchSupport.readScope(request));
            
            if (invoice.isEmpty()) {
                return notFound(errorResponse("Hóa đơn không tồn tại"));
            }
            
            return ok(invoiceToJson(invoice.get()));
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (Exception e) {
            return internalServerError(errorResponse("Lỗi: " + e.getMessage()));
        }
    }
    
    /**
     * Endpoint 2: GET /code/:code
     * Lấy hóa đơn theo code
     */
    public Result getInvoiceByCode(Http.Request request, String code) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            Optional<Invoice> invoice = invoiceService.getInvoiceByCode(
                    code, SalesBranchSupport.readScope(request));
            
            if (invoice.isEmpty()) {
                return notFound(errorResponse("Hóa đơn không tồn tại"));
            }
            
            return ok(invoiceToJson(invoice.get()));
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (Exception e) {
            return internalServerError(errorResponse("Lỗi: " + e.getMessage()));
        }
    }
    
    /**
     * Endpoint 3: GET /by-customer/:customerId
     * Lấy lịch sử hóa đơn của customer (phân trang)
     */
    public Result getInvoicesByCustomerId(Http.Request request, Long customerId) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            Long branchScope = SalesBranchSupport.readScope(request);
            int page = 1;
            int pageSize = 20;
            
            String pageStr = request.getQueryString("page");
            if (pageStr != null) {
                page = Integer.parseInt(pageStr);
            }
            
            String pageSizeStr = request.getQueryString("pageSize");
            if (pageSizeStr != null) {
                pageSize = Integer.parseInt(pageSizeStr);
            }
            
            List<Invoice> invoices = invoiceService.getInvoicesByCustomerId(
                    customerId, page, pageSize, branchScope);
            
            ArrayNode invoiceArray = Json.newArray();
            for (Invoice inv : invoices) {
                invoiceArray.add(invoiceToJson(inv));
            }
            
            ObjectNode response = Json.newObject();
            response.put("success", true);
            response.put("customerId", customerId);
            response.put("page", page);
            response.put("pageSize", pageSize);
            response.put("total", invoices.size());
            response.set("data", invoiceArray);
            response.set("items", invoiceArray);
            
            return ok(response);
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (Exception e) {
            return internalServerError(errorResponse("Lỗi: " + e.getMessage()));
        }
    }
    
    /**
     * Endpoint 4: GET /by-status/:status
     * Lấy hóa đơn theo status (COMPLETED, CANCELLED, DRAFT, PROCESSING)
     */
    public Result getInvoicesByStatus(Http.Request request, String status) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            Long branchScope = SalesBranchSupport.readScope(request);
            int page = 1;
            int pageSize = 20;
            
            String pageStr = request.getQueryString("page");
            if (pageStr != null) {
                page = Integer.parseInt(pageStr);
            }
            
            String pageSizeStr = request.getQueryString("pageSize");
            if (pageSizeStr != null) {
                pageSize = Integer.parseInt(pageSizeStr);
            }
            
            InvoiceStatus invoiceStatus = InvoiceStatus.valueOf(status.toUpperCase());
            List<Invoice> invoices = invoiceService.getInvoicesByStatus(
                    invoiceStatus, page, pageSize, branchScope);
            
            ArrayNode invoiceArray = Json.newArray();
            for (Invoice inv : invoices) {
                invoiceArray.add(invoiceToJson(inv));
            }
            
            ObjectNode response = Json.newObject();
            response.put("success", true);
            response.put("status", status);
            response.put("page", page);
            response.put("pageSize", pageSize);
            response.put("total", invoices.size());
            response.set("data", invoiceArray);
            
            return ok(response);
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (IllegalArgumentException e) {
            return badRequest(errorResponse("Status không hợp lệ: " + status));
        } catch (Exception e) {
            return internalServerError(errorResponse("Lỗi: " + e.getMessage()));
        }
    }
    
    /**
     * Endpoint 5: GET /by-branch/:branchId/date/:date
     * Lấy hóa đơn theo chi nhánh & ngày (dùng báo cáo)
     * date format: YYYY-MM-DD
     */
    public Result getInvoicesByBranchAndDate(Http.Request request, Long branchId, String date) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            branchId = SalesBranchSupport.requirePathBranch(request, branchId);
            LocalDate localDate = LocalDate.parse(date);
            List<Invoice> invoices = invoiceService.getInvoicesByBranchAndDate(branchId, localDate);
            
            ArrayNode invoiceArray = Json.newArray();
            for (Invoice inv : invoices) {
                invoiceArray.add(invoiceToJson(inv));
            }
            
            ObjectNode response = Json.newObject();
            response.put("success", true);
            response.put("branchId", branchId);
            response.put("date", date);
            response.put("total", invoices.size());
            response.set("data", invoiceArray);
            
            return ok(response);
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (Exception e) {
            return internalServerError(errorResponse("Lỗi: " + e.getMessage()));
        }
    }
    
    /**
     * Endpoint 6: POST /:invoiceId/cancel
     * Hủy hóa đơn (HỦY HÓA ĐƠN API - TÍCH HỢP INVENTORY + AUDIT LOG)
     * 
     * Request body: { "reason": "lý do hủy" }
     * 
     * Flow:
     * - Kiểm tra xem có thể hủy không
     * - Gọi InvoiceService.cancelInvoice() với cancelledBy (from token) và reason
     * - Service gọi Inventory API để hoàn trả tồn kho
     * - Service gọi Auth Service để ghi nhật ký hủy
     * - Nếu thành công → update status = CANCELLED
     * - Nếu thất bại → trả về error
     */
    public Result cancelInvoice(Http.Request request, Long invoiceId) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("AD");
            long branchId = SalesBranchSupport.requireWriteBranch(request);
            SalesBranchSupport.verifyBodyBranch(request.body().asJson(), branchId);
            // Kiểm tra xem có thể hủy không
            if (!invoiceService.canCancelInvoice(invoiceId, branchId)) {
                return status(409, errorResponse("Hóa đơn không thể hủy ở trạng thái hiện tại"));
            }
            
            // Hủy hóa đơn (gọi Inventory API hoàn trả tồn kho)
            boolean cancelled = invoiceService.cancelInvoice(invoiceId, branchId, request);
            
            if (cancelled) {
                auditLogClient.record(
                        request, "INVOICE_CANCELLED", "Invoice", invoiceId, "cancelled");
                ObjectNode response = Json.newObject();
                response.put("success", true);
                response.put("message", "Hủy hóa đơn thành công (tồn kho đã hoàn trả)");
                response.put("invoiceId", invoiceId);
                response.put("status", "CANCELLED");
                return ok(response);
            } else {
                return internalServerError(errorResponse("Hủy hóa đơn thất bại"));
            }
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (IllegalArgumentException e) {
            return badRequest(errorResponse(e.getMessage()));
        } catch (IllegalStateException e) {
            return status(409, errorResponse(e.getMessage()));
        } catch (RuntimeException e) {
            return internalServerError(errorResponse("Lỗi khi hủy hóa đơn: " + e.getMessage()));
        } catch (Exception e) {
            return internalServerError(errorResponse("Lỗi: " + e.getMessage()));
        }
    }
    
    /**
     * Endpoint 7: GET /:invoiceId/can-cancel
     * Kiểm tra có thể hủy hóa đơn không
     */
    public Result canCancelInvoice(Http.Request request, Long invoiceId) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("AD");
            boolean canCancel = invoiceService.canCancelInvoice(
                    invoiceId, SalesBranchSupport.readScope(request));
            
            ObjectNode response = Json.newObject();
            response.put("success", true);
            response.put("invoiceId", invoiceId);
            response.put("canCancel", canCancel);
            
            return ok(response);
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (Exception e) {
            return internalServerError(errorResponse("Lỗi: " + e.getMessage()));
        }
    }
    
    /**
     * Endpoint 8: GET /:invoiceId/can-return
     * Kiểm tra có thể trả hàng không (chỉ hóa đơn COMPLETED mới trả được)
     */
    public Result canReturnInvoice(Http.Request request, Long invoiceId) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            boolean canReturn = invoiceService.canReturnInvoice(
                    invoiceId, SalesBranchSupport.readScope(request));
            
            ObjectNode response = Json.newObject();
            response.put("success", true);
            response.put("invoiceId", invoiceId);
            response.put("canReturn", canReturn);
            
            return ok(response);
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (Exception e) {
            return internalServerError(errorResponse("Lỗi: " + e.getMessage()));
        }
    }
    
    /**
     * Endpoint 9: GET /branch/:branchId/revenue/date/:date
     * Doanh thu theo ngày (sum của TotalAmount của tất cả invoices COMPLETED)
     * date format: YYYY-MM-DD
     */
    public Result getTotalRevenueByDate(Http.Request request, Long branchId, String date) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("AD");
            branchId = SalesBranchSupport.requirePathBranch(request, branchId);
            LocalDate localDate = LocalDate.parse(date);
            BigDecimal revenue = invoiceService.getTotalRevenueByDate(branchId, localDate);
            
            ObjectNode response = Json.newObject();
            response.put("success", true);
            response.put("branchId", branchId);
            response.put("date", date);
            response.put("totalRevenue", revenue);
            
            return ok(response);
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (Exception e) {
            return internalServerError(errorResponse("Lỗi: " + e.getMessage()));
        }
    }
    
    /**
     * Endpoint 10: GET /status/:status/list
     * Danh sách hóa đơn theo status (phân trang)
     */
    public Result getInvoicesByStatusPaginated(Http.Request request, String status) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            Long branchScope = SalesBranchSupport.readScope(request);
            int page = 1;
            int pageSize = 20;
            
            String pageStr = request.getQueryString("page");
            if (pageStr != null) {
                page = Integer.parseInt(pageStr);
            }
            
            String pageSizeStr = request.getQueryString("pageSize");
            if (pageSizeStr != null) {
                pageSize = Integer.parseInt(pageSizeStr);
            }
            
            InvoiceStatus invoiceStatus = InvoiceStatus.valueOf(status.toUpperCase());
            List<Invoice> invoices = invoiceService.getInvoicesByStatus(
                    invoiceStatus, page, pageSize, branchScope);
            
            ArrayNode invoiceArray = Json.newArray();
            for (Invoice inv : invoices) {
                invoiceArray.add(invoiceToJson(inv));
            }
            
            ObjectNode response = Json.newObject();
            response.put("success", true);
            response.put("status", status);
            response.put("page", page);
            response.put("pageSize", pageSize);
            response.put("total", invoices.size());
            response.set("data", invoiceArray);
            
            return ok(response);
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (Exception e) {
            return internalServerError(errorResponse("Lỗi: " + e.getMessage()));
        }
    }
    
    /**
     * Endpoint 11: POST /create
     * Lập hóa đơn mới (Tạo hóa đơn) - BE-47
     * 
     * Request body:
     * {
     *   "branchId": 2,
     *   "userId": 1,
     *   "shiftId": 10,  (optional)
     *   "customerId": 5,  (optional)
     *   "prescriptionId": null  (optional)
     * }
     * 
     * Response: 201 (Created)
     * {
     *   "success": true,
     *   "invoiceId": 1,
     *   "invoiceCode": "2-20261126-001",
     *   "status": "DRAFT",
     *   "message": "Hóa đơn được tạo thành công"
     * }
     */
    public Result createInvoice(Http.Request request) {
        try {
            BranchContext context = SalesBranchSupport.context(request);
            context.requireRole("SP", "AD");
            JsonNode body = request.body().asJson();
            
            if (body == null) {
                return badRequest(errorResponse("Request body không được null"));
            }
            
            long branchId = SalesBranchSupport.requireWriteBranch(request);
            SalesBranchSupport.verifyBodyBranch(body, branchId);
            long userId = context.userId();
            SalesBranchSupport.verifyBodyActor(body, "userId", userId);
            Long shiftId = body.has("shiftId") && !body.get("shiftId").isNull() ? body.get("shiftId").asLong() : null;
            Long customerId = body.has("customerId") && !body.get("customerId").isNull() ? body.get("customerId").asLong() : null;
            Long prescriptionId = body.has("prescriptionId") && !body.get("prescriptionId").isNull() ? body.get("prescriptionId").asLong() : null;
            
            // Tạo hóa đơn
            Invoice invoice = invoiceService.createInvoice(branchId, userId, shiftId, customerId, prescriptionId);
            
            ObjectNode response = Json.newObject();
            response.put("success", true);
            response.put("invoiceId", invoice.getInvoiceId());
            response.put("invoiceCode", invoice.getInvoiceCode());
            response.put("branchId", invoice.getBranchId());
            response.put("userId", invoice.getUserId());
            response.put("status", invoice.getStatus().name());
            response.put("message", "Hóa đơn được tạo thành công");
            
            return created(response);
            
        } catch (BranchContextException e) {
            return SalesBranchSupport.error(request, e);
        } catch (IllegalArgumentException e) {
            return badRequest(errorResponse(e.getMessage()));
        } catch (Exception e) {
            return internalServerError(errorResponse("Lỗi tạo hóa đơn: " + e.getMessage()));
        }
    }
    
    // ============ HELPER METHODS ============
    
    private ObjectNode invoiceToJson(Invoice invoice) {
        ObjectNode json = Json.newObject();
        json.put("invoiceId", invoice.getInvoiceId());
        json.put("invoiceCode", invoice.getInvoiceCode());
        json.put("branchId", invoice.getBranchId());
        json.put("userId", invoice.getUserId());
        
        if (invoice.getShiftId() != null) {
            json.put("shiftId", invoice.getShiftId());
        }

        if (invoice.getCustomerId() != null) {
            json.put("customerId", invoice.getCustomerId());
        }
        if (invoice.getPrescriptionId() != null) {
            json.put("prescriptionId", invoice.getPrescriptionId());
        }
        
        json.put("invoiceDate", invoice.getInvoiceDate().toString());
        json.put("status", invoice.getStatus().name());
        json.put("subtotal", invoice.getSubtotal());
        json.put("discountAmount", invoice.getDiscountAmount());
        json.put("totalAmount", invoice.getTotalAmount());
        if (invoice.getPromotionCode() != null) {
            json.put("promotionCode", invoice.getPromotionCode());
            json.put("promotionPercent", invoice.getPromotionPercent());
        }
        
        if (invoice.getPaymentMethod() != null) {
            json.put("paymentMethod", invoice.getPaymentMethod().name());
        }
        if (invoice.getPaymentStatus() != null) {
            json.put("paymentStatus", invoice.getPaymentStatus().name());
        }
        if (invoice.getAmountPaid() != null) {
            json.put("amountPaid", invoice.getAmountPaid());
        }
        if (invoice.getPaidAt() != null) {
            json.put("paidAt", invoice.getPaidAt().toString());
        }
        if (invoice.getNote() != null) {
            json.put("note", invoice.getNote());
        }
        
        return json;
    }

    private int parsePositiveQuery(Http.Request request, String name, int defaultValue) {
        String value = request.getQueryString(name);
        if (value == null || value.isBlank()) return defaultValue;
        int parsed = Integer.parseInt(value);
        if (parsed < 1) throw new IllegalArgumentException(name + " must be >= 1");
        return parsed;
    }
    
    private ObjectNode errorResponse(String message) {
        ObjectNode response = Json.newObject();
        response.put("success", false);
        response.put("message", message);
        return response;
    }

    private ObjectNode errorResponse(String code, String message) {
        ObjectNode response = errorResponse(message);
        response.put("code", code);
        return response;
    }

    private ObjectNode inventoryErrorResponse(clients.InventoryClientException error) {
        try {
            JsonNode parsed = Json.parse(error.getResponseBody());
            if (parsed.isObject()) return (ObjectNode) parsed;
        } catch (RuntimeException ignored) {
            // Return a stable envelope if the upstream response is not JSON.
        }
        return errorResponse("INVENTORY_ERROR", "Inventory Service returned HTTP " + error.getStatusCode());
    }
}
