package services;

import clients.InventoryClient;
import models.Invoice;
import models.InvoiceDetail;
import models.SalesReturn;
import play.mvc.Http;
import repositories.InvoiceRepository;
import repositories.SalesReturnRepository;
import security.SalesBranchSupport;

import javax.inject.Inject;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * SalesReturnService - Business logic cho quy trình trả hàng & đổi hàng (BE-80).
 *
 * Chức năng chính:
 * - Đối chiếu hóa đơn gốc (tồn tại, đúng chi nhánh, trạng thái COMPLETED)
 * - Lập, duyệt, hủy, xóa và tra cứu phiếu trả hàng
 * - Tính tiền hoàn theo số lượng cơ sở (quantityBase) và giá bán thực tế
 * - Hoàn tồn qua InventoryClient khi duyệt phiếu trả
 * - Tính chênh lệch tiền khi đổi hàng
 */
public class SalesReturnService {

    private final SalesReturnRepository salesReturnRepository;
    private final InvoiceRepository invoiceRepository;
    private final InventoryClient inventoryClient;

    @Inject
    public SalesReturnService(
            SalesReturnRepository salesReturnRepository,
            InvoiceRepository invoiceRepository,
            InventoryClient inventoryClient) {
        this.salesReturnRepository = salesReturnRepository;
        this.invoiceRepository = invoiceRepository;
        this.inventoryClient = inventoryClient;
    }

    /**
     * UC-BH-07.1: Lấy phiếu trả theo ID.
     */
    public Optional<SalesReturn> getSalesReturnById(Long salesReturnId) {
        return getSalesReturnById(salesReturnId, null);
    }

    public Optional<SalesReturn> getSalesReturnById(Long salesReturnId, Long branchScope) {
        if (salesReturnId == null || salesReturnId <= 0) {
            return Optional.empty();
        }
        return salesReturnRepository.findById(salesReturnId, branchScope)
                .map(salesReturn -> {
                    salesReturn.setDetails(salesReturnRepository.findDetailsByReturnId(salesReturnId));
                    return salesReturn;
                });
    }

    public List<models.SalesReturnDetail> getSalesReturnDetails(Long salesReturnId) {
        return salesReturnRepository.findDetailsByReturnId(salesReturnId);
    }

    /**
     * UC-BH-07.2: Lấy phiếu trả theo mã phiếu.
     */
    public Optional<SalesReturn> getSalesReturnByCode(String returnCode) {
        return getSalesReturnByCode(returnCode, null);
    }

    public Optional<SalesReturn> getSalesReturnByCode(String returnCode, Long branchScope) {
        if (returnCode == null || returnCode.trim().isEmpty()) {
            return Optional.empty();
        }
        return salesReturnRepository.findByReturnCode(returnCode, branchScope)
                .map(salesReturn -> {
                    salesReturn.setDetails(salesReturnRepository.findDetailsByReturnId(salesReturn.getSalesReturnId()));
                    return salesReturn;
                });
    }

    /**
     * UC-BH-07.3: Lập phiếu trả mới & đối chiếu hóa đơn gốc phải ở trạng thái COMPLETED.
     */
    public SalesReturn createSalesReturn(SalesReturn salesReturn) throws IllegalArgumentException {
        return createSalesReturn(salesReturn, null);
    }

    public SalesReturn createSalesReturn(SalesReturn salesReturn, Long branchScope) throws IllegalArgumentException {
        if (salesReturn == null) {
            throw new IllegalArgumentException("SalesReturn cannot be null");
        }
        if (salesReturn.getReturnCode() == null
                || !salesReturn.getReturnCode().trim().matches("[A-Za-z0-9._-]{1,30}")) {
            throw new IllegalArgumentException("ReturnCode must use only letters, digits, dot, dash or underscore");
        }
        salesReturn.setReturnCode(salesReturn.getReturnCode().trim());
        if (salesReturn.getInvoiceId() == null || salesReturn.getInvoiceId() <= 0) {
            throw new IllegalArgumentException("InvoiceId must be > 0");
        }
        if (salesReturn.getCreatedBy() == null || salesReturn.getCreatedBy() <= 0) {
            throw new IllegalArgumentException("CreatedBy must be > 0");
        }
        if (salesReturn.getDetails() == null || salesReturn.getDetails().isEmpty()) {
            throw new IllegalArgumentException("At least one return detail is required");
        }
        String note = salesReturn.getNote();
        salesReturn.setNote(note == null || note.isBlank() ? "Customer return" : note.trim());
        if (salesReturn.getNote().length() > 300) {
            throw new IllegalArgumentException("Return note must not exceed 300 characters");
        }

        // Đối chiếu hóa đơn gốc tồn tại, đúng chi nhánh và đã COMPLETED
        Invoice invoice = verifyCompletedInvoice(salesReturn.getInvoiceId(), branchScope);

        // BE-80: Validate return window (7 days from invoice date)
        validateReturn(invoice, salesReturn);

        // Kiểm tra trùng mã phiếu trả
        Optional<SalesReturn> existing = salesReturnRepository.findByReturnCode(salesReturn.getReturnCode());
        if (existing.isPresent()) {
            throw new IllegalArgumentException("ReturnCode already exists: " + salesReturn.getReturnCode());
        }

        if (salesReturn.getReturnDate() == null) {
            salesReturn.setReturnDate(LocalDateTime.now());
        }
        if (salesReturn.getStatus() == null) {
            salesReturn.setStatus(SalesReturn.SalesReturnStatus.DRAFT);
        }

        Long id = salesReturnRepository.create(salesReturn);
        if (id != null) {
            salesReturn.setSalesReturnId(id);
            salesReturn.setDetails(salesReturnRepository.findDetailsByReturnId(id));
            return salesReturn;
        }

        throw new RuntimeException("Failed to create SalesReturn");
    }

    /**
     * UC-BH-07.4: Duyệt phiếu trả (chỉ duyệt khi đang ở trạng thái DRAFT).
     */
    public SalesReturn approveSalesReturn(Long salesReturnId) throws IllegalArgumentException, IllegalStateException {
        return approveSalesReturn(salesReturnId, null);
    }

    public SalesReturn approveSalesReturn(Long salesReturnId, Long branchScope)
            throws IllegalArgumentException, IllegalStateException {
        return approveSalesReturn(salesReturnId, branchScope, null);
    }

    public SalesReturn approveSalesReturn(
            Long salesReturnId, Long branchScope, Http.RequestHeader requestHeader)
            throws IllegalArgumentException, IllegalStateException {
        if (salesReturnId == null || salesReturnId <= 0) {
            throw new IllegalArgumentException("SalesReturnId must be > 0");
        }

        SalesReturn salesReturn = salesReturnRepository.findById(salesReturnId, branchScope)
                .orElseThrow(() -> new IllegalArgumentException("SalesReturn not found with id: " + salesReturnId));

        if (!salesReturn.canApprove()) {
            throw new IllegalStateException("SalesReturn cannot be approved with status: " + salesReturn.getStatus());
        }

        Invoice invoice = verifyCompletedInvoice(salesReturn.getInvoiceId(), branchScope);
        if (invoice.getBranchId() == null || invoice.getBranchId() <= 0) {
            throw new IllegalStateException("Invoice has no valid branch for Inventory return");
        }
        List<models.SalesReturnDetail> details =
                salesReturnRepository.findDetailsByReturnId(salesReturnId);
        if (details.isEmpty()) {
            throw new IllegalStateException("SalesReturn has no saved details");
        }
        salesReturn.setDetails(details);
        Long actorId = requestHeader == null
                ? salesReturn.getCreatedBy() : SalesBranchSupport.actorId(requestHeader);
        String note = salesReturn.getNote();
        if (note == null || note.isBlank()) note = "Customer return";

        try {
            inventoryClient.processSalesReturnInternal(
                    salesReturn.getReturnCode(), invoice.getInvoiceId(), invoice.getBranchId(),
                    actorId, note, details,
                    requestHeader == null ? null : SalesBranchSupport.requestId(requestHeader));
        } catch (Exception e) {
            throw new IllegalStateException(
                    "Inventory could not process Sales return " + salesReturn.getReturnCode(), e);
        }

        SalesReturn approved = salesReturnRepository.approveWithLoyaltyReversal(salesReturnId, branchScope);
        approved.setDetails(salesReturnRepository.findDetailsByReturnId(salesReturnId));
        return approved;
    }

    /**
     * Duyệt phiếu trả kèm đối chiếu hóa đơn gốc và hoàn tồn kho qua InventoryClient
     * (bản gọi nội bộ/test không có Http.RequestHeader).
     */
    public SalesReturn approveAndRestock(Long salesReturnId, Long branchScope) {
        return approveAndRestock(salesReturnId, branchScope, null);
    }

    /**
     * Duyệt phiếu trả kèm đối chiếu hóa đơn gốc và hoàn tồn kho qua InventoryClient
     * (truyền requestHeader từ controller để giữ ngữ cảnh auth/branch).
     */
    public SalesReturn approveAndRestock(
            Long salesReturnId,
            Long branchScope,
            Http.RequestHeader requestHeader) {
        return approveSalesReturn(salesReturnId, branchScope, requestHeader);
    }

    /**
     * UC-BH-07.5: Hủy phiếu trả.
     */
    public SalesReturn cancelSalesReturn(Long salesReturnId, String cancelReason)
            throws IllegalArgumentException, IllegalStateException {
        return cancelSalesReturn(salesReturnId, cancelReason, null);
    }

    public SalesReturn cancelSalesReturn(Long salesReturnId, String cancelReason, Long branchScope)
            throws IllegalArgumentException, IllegalStateException {
        if (salesReturnId == null || salesReturnId <= 0) {
            throw new IllegalArgumentException("SalesReturnId must be > 0");
        }

        SalesReturn salesReturn = salesReturnRepository.findById(salesReturnId, branchScope)
                .orElseThrow(() -> new IllegalArgumentException("SalesReturn not found with id: " + salesReturnId));

        if (!salesReturn.canCancel()) {
            throw new IllegalStateException("SalesReturn cannot be cancelled with status: " + salesReturn.getStatus());
        }

        salesReturn.setStatus(SalesReturn.SalesReturnStatus.CANCELLED);
        salesReturn.setNote(cancelReason);

        boolean updated = salesReturnRepository.update(salesReturn, branchScope);
        if (!updated) {
            throw new RuntimeException("Failed to cancel SalesReturn");
        }

        return salesReturn;
    }

    /**
     * UC-BH-07.6: Lấy tất cả phiếu trả của một hóa đơn.
     */
    public List<SalesReturn> getSalesReturnsByInvoiceId(Long invoiceId) {
        return getSalesReturnsByInvoiceId(invoiceId, null);
    }

    public List<SalesReturn> getSalesReturnsByInvoiceId(Long invoiceId, Long branchScope) {
        if (invoiceId == null || invoiceId <= 0) {
            return Collections.emptyList();
        }
        List<SalesReturn> returns = salesReturnRepository.findByInvoiceId(invoiceId, branchScope);
        for (SalesReturn salesReturn : returns) {
            salesReturn.setDetails(salesReturnRepository.findDetailsByReturnId(salesReturn.getSalesReturnId()));
        }
        return returns;
    }

    /**
     * UC-BH-07.7: Lấy tất cả phiếu trả của một user.
     */
    public List<SalesReturn> getSalesReturnsByUserId(Long userId) {
        return getSalesReturnsByUserId(userId, null);
    }

    public List<SalesReturn> getSalesReturnsByUserId(Long userId, Long branchScope) {
        if (userId == null || userId <= 0) {
            return Collections.emptyList();
        }
        List<SalesReturn> returns = salesReturnRepository.findByCreatedBy(userId, branchScope);
        populateDetails(returns);
        return returns;
    }

    /**
     * UC-BH-07.8: Lấy tất cả phiếu trả có status = DRAFT.
     */
    public List<SalesReturn> getDraftSalesReturns() {
        return getDraftSalesReturns(null);
    }

    public List<SalesReturn> getDraftSalesReturns(Long branchScope) {
        List<SalesReturn> returns = salesReturnRepository.findByStatusDraft(branchScope);
        populateDetails(returns);
        return returns;
    }

    public List<SalesReturn> getSalesReturns(Long branchScope) {
        List<SalesReturn> returns = salesReturnRepository.findAll(branchScope);
        populateDetails(returns);
        return returns;
    }

    public SalesReturn updateSalesReturn(Long id, String reasonCode, String note,
                                         Long branchScope) {
        SalesReturn salesReturn = salesReturnRepository.findById(id, branchScope)
                .orElseThrow(() -> new IllegalArgumentException("SalesReturn not found"));
        if (!salesReturn.canCancel()) {
            throw new IllegalStateException("Only DRAFT sales returns can be updated");
        }
        salesReturn.setReturnReasonCode(reasonCode);
        salesReturn.setNote(note);
        if (!salesReturnRepository.update(salesReturn, branchScope)) {
            throw new RuntimeException("Failed to update SalesReturn");
        }
        return salesReturn;
    }

    public SalesReturn completeSalesReturn(Long id, Long branchScope) {
        SalesReturn salesReturn = salesReturnRepository.findById(id, branchScope)
                .orElseThrow(() -> new IllegalArgumentException("SalesReturn not found"));
        if (!salesReturn.canComplete()) {
            throw new IllegalStateException("Only APPROVED sales returns can be completed");
        }
        if (!salesReturnRepository.transitionStatus(
                id, SalesReturn.SalesReturnStatus.COMPLETED,
                SalesReturn.SalesReturnStatus.APPROVED, branchScope)) {
            throw new IllegalStateException("SalesReturn status changed concurrently");
        }
        salesReturn.setStatus(SalesReturn.SalesReturnStatus.COMPLETED);
        return salesReturn;
    }

    /**
     * UC-BH-07.9: Xóa phiếu trả (chỉ áp dụng cho phiếu DRAFT).
     */
    public boolean deleteSalesReturn(Long salesReturnId) throws IllegalArgumentException, IllegalStateException {
        return deleteSalesReturn(salesReturnId, null);
    }

    public boolean deleteSalesReturn(Long salesReturnId, Long branchScope)
            throws IllegalArgumentException, IllegalStateException {
        if (salesReturnId == null || salesReturnId <= 0) {
            throw new IllegalArgumentException("SalesReturnId must be > 0");
        }

        Optional<SalesReturn> salesReturn = salesReturnRepository.findById(salesReturnId, branchScope);
        if (salesReturn.isEmpty()) {
            return false;
        }
        if (!salesReturn.get().canCancel()) {
            throw new IllegalStateException(
                    "Only DRAFT sales returns can be deleted (status: " + salesReturn.get().getStatus() + ")");
        }

        return salesReturnRepository.delete(salesReturnId, branchScope);
    }

    public int getSalesReturnCountByInvoiceId(Long invoiceId) {
        return getSalesReturnCountByInvoiceId(invoiceId, null);
    }

    public int getSalesReturnCountByInvoiceId(Long invoiceId, Long branchScope) {
        if (invoiceId == null || invoiceId <= 0) {
            throw new IllegalArgumentException("InvoiceId must be > 0");
        }
        return salesReturnRepository.getCountByInvoiceId(invoiceId, branchScope);
    }

    /**
     * BE-80: Validate sales return business rules
     * - Return window: Must be within 7 days from invoice date
     * - Quantity validation and refund cap are already handled in SalesReturnRepository.insertReturnDetails()
     */
    private void validateReturn(Invoice invoice, SalesReturn salesReturn) {
        if (invoice == null || invoice.getInvoiceDate() == null) {
            throw new IllegalArgumentException("Invoice data is incomplete for validation");
        }

        // Check return window: 7 days from invoice date
        LocalDateTime invoiceDate = invoice.getInvoiceDate();
        LocalDateTime returnDate = salesReturn.getReturnDate() != null 
                ? salesReturn.getReturnDate() 
                : LocalDateTime.now();
        LocalDateTime returnWindowEnd = invoiceDate.plusDays(7);

        if (returnDate.isAfter(returnWindowEnd)) {
            throw new IllegalArgumentException(
                    String.format("Return window expired. Invoice date: %s, Return deadline: %s, Requested return: %s",
                            invoiceDate.toLocalDate(),
                            returnWindowEnd.toLocalDate(),
                            returnDate.toLocalDate()));
        }

        // Note: Quantity and refund validations are already implemented in
        // SalesReturnRepository.insertReturnDetails() with UPDLOCK, HOLDLOCK to prevent race conditions:
        // - Checks if returned quantity exceeds sold quantity per lot
        // - Checks if total refund exceeds invoice paid amount
        // This design keeps transaction-level validations in the repository layer
    }

    private Invoice verifyCompletedInvoice(Long invoiceId, Long branchScope) {
        if (invoiceId == null || invoiceId <= 0) {
            throw new IllegalArgumentException("InvoiceId must be > 0");
        }
        Invoice invoice = invoiceRepository.findById(invoiceId, branchScope)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Invoice not found in the requested branch scope: " + invoiceId));
        if (invoice.getStatus() != Invoice.InvoiceStatus.COMPLETED) {
            throw new IllegalArgumentException(
                    "Sales returns can only be created for completed invoices: " + invoiceId);
        }
        return invoice;
    }

    private void populateDetails(List<SalesReturn> salesReturns) {
        for (SalesReturn salesReturn : salesReturns) {
            salesReturn.setDetails(
                    salesReturnRepository.findDetailsByReturnId(salesReturn.getSalesReturnId()));
        }
    }
}