package services;

import clients.InventoryClient;
import models.Invoice;
import models.InvoiceDetail;
import models.SalesReturn;
import play.mvc.Http;
import repositories.InvoiceRepository;
import repositories.SalesReturnRepository;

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
        return salesReturnRepository.findById(salesReturnId, branchScope);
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
        return salesReturnRepository.findByReturnCode(returnCode, branchScope);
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
        if (salesReturn.getReturnCode() == null || salesReturn.getReturnCode().trim().isEmpty()) {
            throw new IllegalArgumentException("ReturnCode cannot be empty");
        }
        if (salesReturn.getInvoiceId() == null || salesReturn.getInvoiceId() <= 0) {
            throw new IllegalArgumentException("InvoiceId must be > 0");
        }
        if (salesReturn.getCreatedBy() == null || salesReturn.getCreatedBy() <= 0) {
            throw new IllegalArgumentException("CreatedBy must be > 0");
        }

        // Đối chiếu hóa đơn gốc tồn tại, đúng chi nhánh và đã COMPLETED
        verifyCompletedInvoice(salesReturn.getInvoiceId(), branchScope);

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
        if (salesReturnId == null || salesReturnId <= 0) {
            throw new IllegalArgumentException("SalesReturnId must be > 0");
        }

        SalesReturn salesReturn = salesReturnRepository.findById(salesReturnId, branchScope)
                .orElseThrow(() -> new IllegalArgumentException("SalesReturn not found with id: " + salesReturnId));

        if (!salesReturn.canApprove()) {
            throw new IllegalStateException("SalesReturn cannot be approved with status: " + salesReturn.getStatus());
        }

        salesReturn.setStatus(SalesReturn.SalesReturnStatus.APPROVED);

        boolean updated = salesReturnRepository.update(salesReturn, branchScope);
        if (!updated) {
            throw new RuntimeException("Failed to approve SalesReturn");
        }

        return salesReturn;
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
        if (salesReturnId == null || salesReturnId <= 0) {
            throw new IllegalArgumentException("SalesReturnId must be > 0");
        }

        // Lấy phiếu trả và kiểm tra trạng thái hợp lệ để duyệt (DRAFT)
        SalesReturn salesReturn = salesReturnRepository.findById(salesReturnId, branchScope)
                .orElseThrow(() -> new IllegalArgumentException("SalesReturn not found with id: " + salesReturnId));

        if (!salesReturn.canApprove()) {
            throw new IllegalStateException("SalesReturn cannot be approved with status: " + salesReturn.getStatus());
        }

        // Đối chiếu hóa đơn gốc phải tồn tại, thuộc phạm vi chi nhánh và đã COMPLETED
        Invoice invoice = verifyCompletedInvoice(salesReturn.getInvoiceId(), branchScope);

        // Hoàn tồn kho sang inventory-service; bắt Exception để bọc thành lỗi nghiệp vụ rõ ràng
        boolean restored;
        try {
            restored = inventoryClient.restoreStockByInvoiceId(
                    invoice.getInvoiceId(),
                    salesReturn.getCreatedBy(),
                    requestHeader);
        } catch (Exception e) {
            throw new IllegalStateException(
                    "Lỗi khi gọi hoàn tồn cho phiếu trả: " + salesReturn.getReturnCode(), e);
        }

        if (!restored) {
            throw new IllegalStateException("Hoàn tồn thất bại cho phiếu trả: " + salesReturn.getReturnCode());
        }

        // Cập nhật trạng thái phiếu trả sau khi hoàn tồn thành công
        salesReturn.setStatus(SalesReturn.SalesReturnStatus.APPROVED);
        boolean updated = salesReturnRepository.update(salesReturn, branchScope);
        if (!updated) {
            throw new RuntimeException("Failed to approve SalesReturn after restock");
        }

        return salesReturn;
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
        return salesReturnRepository.findByInvoiceId(invoiceId, branchScope);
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
        return salesReturnRepository.findByCreatedBy(userId, branchScope);
    }

    /**
     * UC-BH-07.8: Lấy tất cả phiếu trả có status = DRAFT.
     */
    public List<SalesReturn> getDraftSalesReturns() {
        return getDraftSalesReturns(null);
    }

    public List<SalesReturn> getDraftSalesReturns(Long branchScope) {
        return salesReturnRepository.findByStatusDraft(branchScope);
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

        SalesReturn salesReturn = salesReturnRepository.findById(salesReturnId, branchScope)
                .orElseThrow(() -> new IllegalArgumentException("SalesReturn not found with id: " + salesReturnId));

        if (salesReturn.getStatus() != SalesReturn.SalesReturnStatus.DRAFT) {
            throw new IllegalStateException("Can only delete SalesReturn with status DRAFT");
        }

        return salesReturnRepository.delete(salesReturnId, branchScope);
    }

    /**
     * UC-BH-07.10: Lấy số lượng phiếu trả của một hóa đơn.
     */
    public int getSalesReturnCountByInvoiceId(Long invoiceId) throws IllegalArgumentException {
        return getSalesReturnCountByInvoiceId(invoiceId, null);
    }

    public int getSalesReturnCountByInvoiceId(Long invoiceId, Long branchScope) throws IllegalArgumentException {
        if (invoiceId == null || invoiceId <= 0) {
            throw new IllegalArgumentException("InvoiceId must be > 0");
        }
        return salesReturnRepository.getCountByInvoiceId(invoiceId, branchScope);
    }

    /**
     * Đối chiếu hóa đơn gốc: phải tồn tại, thuộc phạm vi chi nhánh (nếu có) và có trạng thái COMPLETED.
     */
    private Invoice verifyCompletedInvoice(Long invoiceId, Long branchScope) {
        Invoice invoice = invoiceRepository.findById(invoiceId, branchScope)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hóa đơn gốc: " + invoiceId));

        if (invoice.getStatus() != Invoice.InvoiceStatus.COMPLETED) {
            throw new IllegalStateException(
                    "Chỉ được trả/đổi hàng cho hóa đơn đã COMPLETED (hiện tại: " + invoice.getStatus() + ")");
        }
        return invoice;
    }

    /**
     * Tính tiền hoàn cho từng dòng trả theo số lượng cơ sở (quantityBase) và giá bán thực tế.
     */
    public BigDecimal calculateLineRefundAmount(InvoiceDetail detail, BigDecimal returnQtyBase) {
        if (detail == null || returnQtyBase == null || returnQtyBase.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Số lượng trả cơ sở phải lớn hơn 0");
        }
        if (detail.getQuantityBase() == null || detail.getQuantityBase().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("Dòng hóa đơn gốc thiếu QuantityBase hợp lệ");
        }
        if (returnQtyBase.compareTo(detail.getQuantityBase()) > 0) {
            throw new IllegalArgumentException("Số lượng trả vượt quá số lượng đã bán trên hóa đơn gốc");
        }

        BigDecimal effectiveLineTotal = detail.getLineTotal() != null
                ? detail.getLineTotal()
                : detail.getQuantity().multiply(detail.getUnitPrice())
                        .subtract(detail.getDiscountAmount() != null ? detail.getDiscountAmount() : BigDecimal.ZERO);

        BigDecimal unitBasePrice = effectiveLineTotal.divide(
                detail.getQuantityBase(), 6, RoundingMode.HALF_UP);

        return unitBasePrice.multiply(returnQtyBase).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Tính chênh lệch tiền khi đổi hàng:
     * - > 0: khách cần thanh toán thêm
     * - < 0: hoàn thêm tiền chênh lệch cho khách
     */
    public BigDecimal calculateExchangeDifference(BigDecimal refundAmount, BigDecimal exchangeAmount) {
        BigDecimal safeRefund = refundAmount != null ? refundAmount : BigDecimal.ZERO;
        BigDecimal safeExchange = exchangeAmount != null ? exchangeAmount : BigDecimal.ZERO;
        return safeExchange.subtract(safeRefund).setScale(2, RoundingMode.HALF_UP);
    }
}