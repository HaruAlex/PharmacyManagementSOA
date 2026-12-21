package services;

import models.Invoice;
import models.Invoice.InvoiceStatus;
import models.InvoiceDetail;
import models.InvoiceDetailLot;
import repositories.InvoiceDetailLotRepository;
import repositories.InvoiceDetailRepository;
import repositories.InvoiceRepository;
import repositories.PrescriptionRepository;
import repositories.PromotionRepository;
import clients.InventoryClient;
import clients.InventoryClientException;
import clients.CatalogClient;
import com.fasterxml.jackson.databind.JsonNode;
import play.mvc.Http;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.inject.Inject;
import java.math.BigDecimal;

/**
 * InvoiceService - Business Logic cho Invoice (Hóa đơn)
 * 
 * Chức năng:
 * 1. Lấy thông tin hóa đơn
 * 2. Hủy hóa đơn (Cancel Invoice)
 *    - Set Status = CANCELLED
 *    - Gọi Inventory API để hoàn trả tồn kho
 * 3. Lịch sử hóa đơn
 * 
 * Integration:
 * - InventoryClient: Gọi API hoàn trả tồn kho khi hủy
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class InvoiceService {
    
    private final InvoiceRepository invoiceRepository;
    private final InvoiceDetailRepository invoiceDetailRepository;
    private final InvoiceDetailLotRepository invoiceDetailLotRepository;
    private final InventoryClient inventoryClient;
    private final PrescriptionRepository prescriptionRepository;
    private final PromotionRepository promotionRepository;
    private final CatalogClient catalogClient;
    
    @Inject
    public InvoiceService(
            InvoiceRepository invoiceRepository,
            InvoiceDetailRepository invoiceDetailRepository,
            InvoiceDetailLotRepository invoiceDetailLotRepository,
            InventoryClient inventoryClient,
            PrescriptionRepository prescriptionRepository,
            PromotionRepository promotionRepository,
            CatalogClient catalogClient) {
        this.invoiceRepository = invoiceRepository;
        this.invoiceDetailRepository = invoiceDetailRepository;
        this.invoiceDetailLotRepository = invoiceDetailLotRepository;
        this.inventoryClient = inventoryClient;
        this.prescriptionRepository = prescriptionRepository;
        this.promotionRepository = promotionRepository;
        this.catalogClient = catalogClient;
    }
    
    /**
     * USE CASE 1: Lấy thông tin hóa đơn theo ID
     */
    public Optional<Invoice> getInvoiceById(Long invoiceId) {
        return invoiceRepository.findById(invoiceId);
    }

    public Optional<Invoice> getInvoiceById(Long invoiceId, Long branchScope) {
        return invoiceRepository.findById(invoiceId, branchScope);
    }
    
    /**
     * USE CASE 2: Lấy thông tin hóa đơn theo code
     */
    public Optional<Invoice> getInvoiceByCode(String invoiceCode) {
        return invoiceRepository.findByCode(invoiceCode);
    }

    public Optional<Invoice> getInvoiceByCode(String invoiceCode, Long branchScope) {
        return invoiceRepository.findByCode(invoiceCode, branchScope);
    }
    
    /**
     * USE CASE 3: Lấy lịch sử hóa đơn của customer
     */
    public List<Invoice> getInvoicesByCustomerId(Long customerId, int page, int pageSize) {
        return getInvoicesByCustomerId(customerId, page, pageSize, null);
    }

    public List<Invoice> getInvoicesByCustomerId(Long customerId, int page, int pageSize, Long branchScope) {
        if (page < 1) page = 1;
        if (pageSize < 1 || pageSize > 100) pageSize = 20;
        return invoiceRepository.findByCustomerId(customerId, page, pageSize, branchScope);
    }
    
    /**
     * USE CASE 4: Lấy invoices theo status
     */
    public List<Invoice> getInvoicesByStatus(InvoiceStatus status, int page, int pageSize) {
        return getInvoicesByStatus(status, page, pageSize, null);
    }

    public List<Invoice> getInvoicesByStatus(
            InvoiceStatus status, int page, int pageSize, Long branchScope) {
        if (page < 1) page = 1;
        if (pageSize < 1 || pageSize > 100) pageSize = 20;
        return invoiceRepository.findByStatus(status, page, pageSize, branchScope);
    }

    public List<Invoice> getInvoices(int page, int pageSize, Long branchScope) {
        if (page < 1) page = 1;
        if (pageSize < 1 || pageSize > 100) pageSize = 20;
        return invoiceRepository.findAll(page, pageSize, branchScope);
    }
    
    /**
     * USE CASE 5: Lấy invoices của chi nhánh theo ngày (dùng báo cáo)
     */
    public List<Invoice> getInvoicesByBranchAndDate(Long branchId, LocalDate date) {
        return invoiceRepository.findByBranchAndDate(branchId, date);
    }
    
    /**
     * USE CASE 6: Hủy hóa đơn (Cancel Invoice) - CÓ TÍCH HỢP INVENTORY API
     * 
     * Flow:
     * 1. Lấy invoice từ DB
     * 2. Kiểm tra status (chỉ DRAFT, PROCESSING, COMPLETED được phép hủy)
     * 3. Gọi Inventory API để hoàn trả tồn kho
     * 4. Nếu Inventory API thành công → update status = CANCELLED
     * 5. Nếu Inventory API thất bại → throw exception, không hủy hóa đơn
     * 
     * @param invoiceId: ID hóa đơn cần hủy
     * @return true nếu hủy thành công
     */
    public boolean cancelInvoice(Long invoiceId, Long branchScope, Http.RequestHeader originalRequest) {
        Optional<Invoice> invoice = invoiceRepository.findById(invoiceId, branchScope);
        if (invoice.isEmpty()) {
            throw new IllegalArgumentException("Hóa đơn không tồn tại: " + invoiceId);
        }
        Invoice inv = invoice.get();
        if (inv.getStatus() == InvoiceStatus.CANCELLED) {
            throw new IllegalArgumentException("Hóa đơn đã hủy rồi: " + invoiceId);
        }
        if (inv.getStatus() == InvoiceStatus.PROCESSING) {
            throw new IllegalArgumentException("Hóa đơn đang xử lý tồn kho: " + invoiceId);
        }

        if (inv.getStatus() == InvoiceStatus.COMPLETED) {
            try {
                String requestId = originalRequest == null
                        ? "" : security.SalesBranchSupport.requestId(originalRequest);
                if (!inventoryClient.restoreStockByInvoiceIdInternal(
                        inv.getBranchId(), invoiceId, inv.getUserId(), requestId)) {
                    throw new RuntimeException("Inventory Service did not confirm stock restoration");
                }
            } catch (Exception e) {
                throw new RuntimeException("Failed to restore invoice stock in Inventory Service", e);
            }
        }

        return invoiceRepository.cancel(invoiceId, inv.getStatus(), branchScope);
    }

    public JsonNode deductInvoiceStock(
            Long invoiceId, Long branchScope, Http.RequestHeader originalRequest) throws Exception {
        return deductInvoiceStock(invoiceId, branchScope, originalRequest, null);
    }

    public JsonNode deductInvoiceStock(
            Long invoiceId,
            Long branchScope,
            Http.RequestHeader originalRequest,
            Invoice.PaymentMethod paymentMethod) throws Exception {
        Invoice invoice = invoiceRepository.findById(invoiceId, branchScope)
                .orElseThrow(() -> new IllegalArgumentException("Hóa đơn không tồn tại: " + invoiceId));
        if (invoice.getStatus() == InvoiceStatus.COMPLETED) {
            com.fasterxml.jackson.databind.node.ObjectNode replay = play.libs.Json.newObject();
            replay.put("success", true);
            replay.put("invoiceId", invoiceId);
            replay.put("replayed", true);
            return replay;
        }
        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new IllegalArgumentException("Hóa đơn đã bị hủy");
        }

        if (invoice.getStatus() == InvoiceStatus.PROCESSING
                && "RESTORE".equals(invoice.getInventoryOperation())) {
            throw new InventoryPendingException(invoiceId,
                    new IllegalStateException("Stock restoration is pending; do not retry invoice payment"));
        }

        List<InvoiceDetail> details = invoiceDetailRepository.findByInvoiceId(invoiceId);
        if (details.isEmpty()) throw new IllegalArgumentException("Hóa đơn chưa có chi tiết thuốc");
        validateInvoiceDetails(invoiceId, details);
        validatePrescriptionRequirements(invoice, details, originalRequest);

        if (invoice.getStatus() == InvoiceStatus.DRAFT
                && !invoiceRepository.beginProcessing(invoiceId, branchScope, paymentMethod)) {
            Invoice current = invoiceRepository.findById(invoiceId, branchScope)
                    .orElseThrow(() -> new IllegalArgumentException("Hóa đơn không tồn tại: " + invoiceId));
            if (current.getStatus() != InvoiceStatus.PROCESSING) {
                throw new IllegalArgumentException("Hóa đơn không thể bắt đầu xử lý tồn kho");
            }
            invoice = current;
        }

        String requestId = security.SalesBranchSupport.requestId(originalRequest);
        if (!invoiceRepository.markInventoryAttempt(invoiceId)) {
            throw new InventoryPendingException(invoiceId,
                    new IllegalStateException("Invoice processing is already in progress"));
        }
        try {
            JsonNode response = inventoryClient.deductInvoiceStockInternal(
                    invoiceId, invoice.getBranchId(), invoice.getUserId(), details, requestId);
            JsonNode success = response.get("success");
            if (success == null || !success.isBoolean() || !success.booleanValue()) {
                throw new IllegalStateException("Inventory Service returned an invalid deduction response");
            }
            try {
                List<InvoiceDetailLot> allocations = parseAllocations(response, invoiceId, details);
                invoiceDetailLotRepository.replaceByInvoiceId(invoiceId, allocations);
                if (!invoiceRepository.completeProcessing(invoiceId, branchScope, paymentMethod)) {
                    Invoice current = invoiceRepository.findById(invoiceId, branchScope)
                            .orElseThrow(() -> new IllegalStateException("Invoice disappeared during processing"));
                    if (current.getStatus() != InvoiceStatus.COMPLETED) {
                        throw new IllegalStateException("Could not mark invoice as completed after stock deduction");
                    }
                }
                return response;
            } catch (Exception finalizationFailure) {
                compensateFailedFinalization(invoice, branchScope, requestId, finalizationFailure);
                throw new InvoiceCompletionCancelledException(invoiceId, finalizationFailure);
            }
        } catch (InventoryClientException e) {
            if (isOutOfStock(e) || isDeterministicInventoryRejection(e)) {
                if (!invoiceRepository.cancel(invoiceId, InvoiceStatus.PROCESSING, branchScope)) {
                    invoiceRepository.markInventoryError(invoiceId, e.getMessage());
                    throw new InventoryPendingException(invoiceId, e);
                }
            } else {
                invoiceRepository.markInventoryError(invoiceId, e.getMessage());
                play.Logger.warn("[BE-86] requestId=" + requestId + " invoiceId=" + invoiceId
                        + " Inventory outcome is uncertain; invoice remains PROCESSING", e);
            }
            throw e;
        } catch (InventoryPendingException e) {
            throw e;
        } catch (InvoiceCompletionCancelledException e) {
            throw e;
        } catch (Exception e) {
            invoiceRepository.markInventoryError(invoiceId, e.getMessage());
            play.Logger.error("[BE-86] requestId=" + requestId + " invoiceId=" + invoiceId
                    + " processing failed; invoice remains eligible for reconciliation", e);
            throw new InventoryPendingException(invoiceId, e);
        }
    }

    private void compensateFailedFinalization(
            Invoice invoice, Long branchScope, String requestId, Exception finalizationFailure) {
        invoiceRepository.markInventoryRestorePending(invoice.getInvoiceId(), finalizationFailure.getMessage());
        try {
            boolean restored = inventoryClient.restoreStockByInvoiceIdInternal(
                    invoice.getBranchId(), invoice.getInvoiceId(), invoice.getUserId(), requestId);
            if (!restored) throw new IllegalStateException("Inventory did not confirm stock restoration");
            invoiceDetailLotRepository.replaceByInvoiceId(invoice.getInvoiceId(), List.of());
            if (!invoiceRepository.cancel(invoice.getInvoiceId(), InvoiceStatus.PROCESSING, invoice.getBranchId())) {
                throw new IllegalStateException("Invoice could not be cancelled after successful stock restoration");
            }
        } catch (Exception restoreFailure) {
            invoiceRepository.markInventoryError(invoice.getInvoiceId(), restoreFailure.getMessage());
            play.Logger.error("[BE-86] requestId=" + requestId + " invoiceId=" + invoice.getInvoiceId()
                    + " restore failed; reconciliation will retry", restoreFailure);
            throw new InventoryPendingException(invoice.getInvoiceId(), restoreFailure);
        }
    }

    public void reconcileProcessingInvoices(int limit, int staleSeconds, int maxAttempts) {
        for (Invoice invoice : invoiceRepository.findStaleProcessing(limit, staleSeconds, maxAttempts)) {
            reconcileInvoice(invoice, staleSeconds, maxAttempts);
        }
    }

    private void reconcileInvoice(Invoice invoice, int staleSeconds, int maxAttempts) {
        Long invoiceId = invoice.getInvoiceId();
        String requestId = "be86-reconcile-" + invoiceId + "-" + java.util.UUID.randomUUID();
        try {
            if (!invoiceRepository.claimInventoryAttempt(invoiceId, staleSeconds, maxAttempts)) return;
            if ("RESTORE".equals(invoice.getInventoryOperation())) {
                boolean restored = inventoryClient.restoreStockByInvoiceIdInternal(
                        invoice.getBranchId(), invoiceId, invoice.getUserId(), requestId);
                if (!restored) throw new IllegalStateException("Inventory did not confirm stock restoration");
                invoiceDetailLotRepository.replaceByInvoiceId(invoiceId, List.of());
                if (!invoiceRepository.cancel(invoiceId, InvoiceStatus.PROCESSING, invoice.getBranchId())) {
                    throw new IllegalStateException("Invoice could not be cancelled after restoration");
                }
                play.Logger.info("[BE-86] requestId=" + requestId + " invoiceId=" + invoiceId
                        + " reconciliation restored stock and cancelled invoice");
                return;
            }

            List<InvoiceDetail> details = invoiceDetailRepository.findByInvoiceId(invoiceId);
            JsonNode response = inventoryClient.deductInvoiceStockInternal(
                    invoiceId, invoice.getBranchId(), invoice.getUserId(), details, requestId);
            try {
                List<InvoiceDetailLot> allocations = parseAllocations(response, invoiceId, details);
                invoiceDetailLotRepository.replaceByInvoiceId(invoiceId, allocations);
                if (!invoiceRepository.completeProcessing(invoiceId, invoice.getBranchId(), null)) {
                    throw new IllegalStateException("Invoice could not be completed after reconciliation deduction");
                }
            } catch (Exception finalizationFailure) {
                invoiceRepository.markInventoryRestorePending(invoiceId, finalizationFailure.getMessage());
                throw finalizationFailure;
            }
            play.Logger.info("[BE-86] requestId=" + requestId + " invoiceId=" + invoiceId
                    + " reconciliation completed invoice after confirmed deduction");
        } catch (InventoryClientException e) {
            if (isOutOfStock(e) || isDeterministicInventoryRejection(e)) {
                if (invoiceRepository.cancel(invoiceId, InvoiceStatus.PROCESSING, invoice.getBranchId())) {
                    play.Logger.warn("[BE-86] requestId=" + requestId + " invoiceId=" + invoiceId
                            + " reconciliation cancelled invoice after Inventory rejection", e);
                    return;
                }
            }
            recordReconciliationFailure(invoice, requestId, e, maxAttempts);
        } catch (Exception e) {
            recordReconciliationFailure(invoice, requestId, e, maxAttempts);
        }
    }

    private void recordReconciliationFailure(Invoice invoice, String requestId, Exception error, int maxAttempts) {
        invoiceRepository.markInventoryError(invoice.getInvoiceId(), error.getMessage());
        String message = "[BE-86] requestId=" + requestId + " invoiceId=" + invoice.getInvoiceId()
                + " reconciliation failed";
        if (invoice.getInventoryAttemptCount() + 1 >= maxAttempts) {
            play.Logger.error(message + " after maximum attempts; manual reconciliation required", error);
        } else {
            play.Logger.warn(message + "; invoice remains PROCESSING", error);
        }
    }

    private boolean isOutOfStock(InventoryClientException error) {
        models.InventoryErrorType errorType = models.InventoryErrorType.fromException(error);
        return errorType == models.InventoryErrorType.OUT_OF_STOCK;
    }

    private boolean isDeterministicInventoryRejection(InventoryClientException error) {
        models.InventoryErrorType errorType = models.InventoryErrorType.fromException(error);
        return !errorType.isRetriable();
    }

    public InvoiceRepository.PaymentConfirmation confirmPayment(
            Long invoiceId, Long branchScope, BigDecimal amountPaid, Invoice.PaymentMethod paymentMethod) {
        return invoiceRepository.confirmPayment(invoiceId, branchScope, amountPaid, paymentMethod);
    }

    private void validateInvoiceDetails(Long invoiceId, List<InvoiceDetail> details) {
        for (InvoiceDetail detail : details) {
            if (!invoiceId.equals(detail.getInvoiceId())
                    || detail.getInvoiceDetailId() == null
                    || detail.getDrugId() == null
                    || detail.getQuantityBase() == null
                    || detail.getQuantityBase().signum() <= 0) {
                throw new IllegalStateException("Invoice contains an invalid stock detail");
            }
        }
    }

    private void validatePrescriptionRequirements(
            Invoice invoice, List<InvoiceDetail> details, Http.RequestHeader originalRequest) throws Exception {
        models.Prescription prescription = null;
        if (invoice.getPrescriptionId() != null) {
            prescription = prescriptionRepository.findById(
                            invoice.getPrescriptionId(), invoice.getBranchId())
                    .orElseThrow(() -> new IllegalArgumentException("Đơn thuốc không tồn tại"));
        }

        for (InvoiceDetail detail : details) {
            CatalogClient.DrugInfo drug;
            try {
                drug = catalogClient.getDrug(detail.getDrugId(), invoice.getBranchId(), originalRequest);
            } catch (CatalogClient.CatalogClientException e) {
                if (e.getStatusCode() == 404) {
                    throw new IllegalArgumentException("Thuốc không tồn tại trong danh mục: " + detail.getDrugId());
                }
                throw e;
            }
            if (drug.getId() != detail.getDrugId()) {
                throw new IllegalStateException("Catalog Service returned a mismatched drug");
            }
            PrescriptionSalePolicy.validate(
                    prescription,
                    drug.isPrescriptionRequired(),
                    drug.isControlledDrug(),
                    invoice.getCustomerId());
        }
    }

    public List<Invoice> getDraftInvoices(Long userId, Long branchId) {
        if (userId == null || userId <= 0 || branchId == null || branchId <= 0) {
            throw new IllegalArgumentException("UserId and BranchId must be positive");
        }
        return invoiceRepository.findDraftsByUserAndBranch(userId, branchId);
    }

    public Invoice applyPromotion(Long invoiceId, Long branchScope, String promotionCode) {
        if (promotionCode == null || promotionCode.trim().isEmpty()) {
            throw new IllegalArgumentException("PromotionCode cannot be empty");
        }
        Invoice invoice = invoiceRepository.findById(invoiceId, branchScope)
                .orElseThrow(() -> new IllegalArgumentException("Hóa đơn không tồn tại"));
        if (invoice.getStatus() != InvoiceStatus.DRAFT) {
            throw new IllegalArgumentException("Chỉ có thể áp dụng khuyến mãi cho hóa đơn DRAFT");
        }

        models.Promotion promotion = promotionRepository
                .findActiveByCode(promotionCode.trim(), LocalDate.now())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Mã khuyến mãi không hợp lệ, chưa kích hoạt hoặc ngoài thời gian áp dụng"));
        if (!invoiceRepository.applyPromotion(
                invoiceId, branchScope, promotion.getCode(), promotion.getDiscountPercent())) {
            throw new IllegalStateException("Không thể cập nhật khuyến mãi cho hóa đơn");
        }
        return invoiceRepository.findById(invoiceId, branchScope)
                .orElseThrow(() -> new IllegalStateException("Hóa đơn không tồn tại sau khi cập nhật"));
    }

    private List<InvoiceDetailLot> parseAllocations(
            JsonNode response, Long invoiceId, List<InvoiceDetail> details) {
        JsonNode allocationNodes = response.get("allocations");
        if (allocationNodes == null || !allocationNodes.isArray()) {
            throw new IllegalStateException("Inventory Service response is missing allocations");
        }
        Map<Long, InvoiceDetail> detailsById = new HashMap<>();
        Map<Long, java.math.BigDecimal> totals = new HashMap<>();
        for (InvoiceDetail detail : details) {
            detailsById.put(detail.getInvoiceDetailId(), detail);
        }

        List<InvoiceDetailLot> allocations = new ArrayList<>();
        for (JsonNode node : allocationNodes) {
            if (!node.isObject()) {
                throw new IllegalStateException("Inventory Service returned an invalid allocation");
            }
            long detailId = requiredPositiveLong(node.get("invoiceDetailId"));
            long drugId = requiredPositiveLong(node.get("drugId"));
            long lotId = requiredPositiveLong(node.get("lotId"));
            java.math.BigDecimal quantity = requiredPositiveDecimal(node.get("quantityBase"));
            java.math.BigDecimal cost = requiredNonNegativeDecimal(node.get("costBaseAtSale"));
            InvoiceDetail detail = detailsById.get(detailId);
            if (detail == null || detail.getDrugId() != drugId) {
                throw new IllegalStateException("Inventory allocation does not match an invoice detail");
            }
            totals.merge(detailId, quantity, java.math.BigDecimal::add);
            allocations.add(new InvoiceDetailLot(detailId, lotId, quantity, cost));
        }
        if (allocations.isEmpty()) {
            throw new IllegalStateException("Inventory Service returned no allocations");
        }
        for (InvoiceDetail detail : details) {
            java.math.BigDecimal allocated = totals.get(detail.getInvoiceDetailId());
            if (allocated == null || allocated.compareTo(detail.getQuantityBase()) != 0) {
                throw new IllegalStateException("Inventory allocation quantity does not match invoice detail");
            }
        }
        return allocations;
    }

    private long requiredPositiveLong(JsonNode value) {
        if (value == null || !value.isIntegralNumber() || !value.canConvertToLong()
                || value.longValue() <= 0) {
            throw new IllegalStateException("Inventory Service returned an invalid allocation ID");
        }
        return value.longValue();
    }

    private java.math.BigDecimal requiredPositiveDecimal(JsonNode value) {
        if (value == null || !value.isNumber() || value.decimalValue().signum() <= 0) {
            throw new IllegalStateException("Inventory Service returned an invalid allocation quantity");
        }
        return value.decimalValue();
    }

    private java.math.BigDecimal requiredNonNegativeDecimal(JsonNode value) {
        if (value == null || !value.isNumber() || value.decimalValue().signum() < 0) {
            throw new IllegalStateException("Inventory Service returned an invalid allocation cost");
        }
        return value.decimalValue();
    }

    
    /**
     * USE CASE 7: Lấy tất cả invoices COMPLETED (dùng báo cáo doanh thu)
     */
    public List<Invoice> getCompletedInvoices(int page, int pageSize) {
        return getInvoicesByStatus(InvoiceStatus.COMPLETED, page, pageSize);
    }
    
    /**
     * USE CASE 8: Kiểm tra invoice có thể hủy không
     * - Chỉ hủy được nếu Status != CANCELLED
     */
    public boolean canCancelInvoice(Long invoiceId, Long branchScope) {
        Optional<Invoice> invoice = invoiceRepository.findById(invoiceId, branchScope);
        if (invoice.isEmpty()) {
            return false;
        }
        return invoice.get().getStatus() == InvoiceStatus.DRAFT
                || invoice.get().getStatus() == InvoiceStatus.COMPLETED;
    }
    
    /**
     * USE CASE 9: Kiểm tra invoice có thể trả hàng không
     * - Chỉ trả được nếu Status = COMPLETED (hóa đơn hoàn tất)
     */
    public boolean canReturnInvoice(Long invoiceId, Long branchScope) {
        Optional<Invoice> invoice = invoiceRepository.findById(invoiceId, branchScope);
        if (invoice.isEmpty()) {
            return false;
        }
        return invoice.get().getStatus() == InvoiceStatus.COMPLETED;
    }

    /**
     * USE CASE 10: Lấy doanh thu theo ngày (subtotal tất cả invoices COMPLETED)
     */
    public BigDecimal getTotalRevenueByDate(Long branchId, LocalDate date) {
        List<Invoice> invoices = invoiceRepository.findByBranchAndDate(branchId, date);
        return invoices.stream()
            .filter(inv -> inv.getStatus() == InvoiceStatus.COMPLETED)
            .map(Invoice::getTotalAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
    
    /**
     * USE CASE 11: Tạo hóa đơn mới (Lập hóa đơn) - BE-47
     * 
     * Flow:
     * 1. Validate dữ liệu đầu vào
     * 2. Sinh invoiceCode = <branchId>-<yyyyMMdd>-<seq>
     * 3. Create invoice với status = DRAFT
     * 4. Trả về invoice vừa tạo (invoiceId sẽ được set bởi database)
     * 
     * @param branchId Chi nhánh
     * @param userId Nhân viên tạo
     * @param shiftId Ca làm việc (nullable)
     * @param customerId Khách hàng (nullable)
     * @param prescriptionId Đơn thuốc (nullable)
     * @return Invoice vừa tạo
     */
    public Invoice createInvoice(Long branchId, Long userId, Long shiftId, Long customerId, Long prescriptionId) {
        return createInvoice(branchId, userId, shiftId, customerId, prescriptionId, null);
    }
    
    /**
     * BE-86: Tạo hóa đơn mới với hỗ trợ idempotency key
     * 
     * @param branchId Chi nhánh
     * @param userId Nhân viên tạo
     * @param shiftId Ca làm việc (nullable)
     * @param customerId Khách hàng (nullable)
     * @param prescriptionId Đơn thuốc (nullable)
     * @param idempotencyKey Key để tránh tạo trùng (nullable)
     * @return Invoice vừa tạo hoặc invoice đã tồn tại
     */
    public Invoice createInvoice(Long branchId, Long userId, Long shiftId, 
                                 Long customerId, Long prescriptionId, String idempotencyKey) {
        // BE-86: Check idempotency key first
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<Invoice> existing = invoiceRepository.findByIdempotencyKey(idempotencyKey.trim());
            if (existing.isPresent()) {
                play.Logger.info("[BE-86] Idempotent request detected, returning existing invoice: " + 
                               existing.get().getInvoiceId());
                return existing.get();
            }
        }
        
        // Validate
        if (branchId == null || userId == null) {
            throw new IllegalArgumentException("BranchId và UserId không được null");
        }
        
        // Tạo invoice code: <branchId>-<yyyyMMdd>-<seq>
        // Ví dụ: 2-20261126-001
        String invoiceCode = generateInvoiceCode(branchId);
        
        // Tạo invoice mới
        Invoice invoice = new Invoice(branchId, userId, invoiceCode);
        invoice.setShiftId(shiftId);
        invoice.setCustomerId(customerId);
        invoice.setPrescriptionId(prescriptionId);
        invoice.setStatus(InvoiceStatus.DRAFT);
        invoice.setInvoiceDate(java.time.LocalDateTime.now());
        invoice.setSubtotal(BigDecimal.ZERO);
        invoice.setDiscountAmount(BigDecimal.ZERO);
        invoice.setTotalAmount(BigDecimal.ZERO);
        invoice.setIdempotencyKey(idempotencyKey); // BE-86: Set idempotency key
        
        // Insert vào database
        Long invoiceId = invoiceRepository.create(invoice);
        invoice.setInvoiceId(invoiceId);
        
        return invoice;
    }
    
    /**
     * Generate invoice code: <branchId>-<yyyyMMdd>-<seq>
     * 
     * Ví dụ: 2-20261126-001
     * - 2: branchId
     * - 20261126: yyyyMMdd (date)
     * - 001: sequence number (sẽ tính từ database query để ensure uniqueness)
     */
    private String generateInvoiceCode(Long branchId) {
        java.time.LocalDate today = java.time.LocalDate.now();
        String dateStr = today.format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"));
        
        // TODO: Query database để lấy seq number của hôm nay
        // Tạm thời hardcode seq = 001
        return String.format("%d-%s-001", branchId, dateStr);
    }
}
