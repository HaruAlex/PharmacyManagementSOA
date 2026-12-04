package services;

import models.SalesReturn;
import repositories.SalesReturnRepository;

import javax.inject.Inject;
import java.time.LocalDateTime;
import java.util.*;

/**
 * SalesReturnService - Business logic cho phiếu trả hàng
 * 
 * Xử lý:
 * - Lập phiếu trả mới
 * - Duyệt phiếu trả
 * - Hủy phiếu trả
 * - Tìm kiếm phiếu trả
 * - Kiểm tra logic ràng buộc
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class SalesReturnService {
    
    private final SalesReturnRepository salesReturnRepository;
    
    @Inject
    public SalesReturnService(SalesReturnRepository salesReturnRepository) {
        this.salesReturnRepository = salesReturnRepository;
    }
    
    /**
     * UC-BH-07.1: Lấy phiếu trả theo ID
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
     * UC-BH-07.2: Lấy phiếu trả theo mã phiếu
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
     * UC-BH-07.3: Lập phiếu trả mới
     * 
     * Validation:
     * - returnCode != null, unique
     * - invoiceId > 0
     * - createdBy > 0
     * - Status = DRAFT
     */
    public SalesReturn createSalesReturn(SalesReturn salesReturn) throws IllegalArgumentException {
        return createSalesReturn(salesReturn, null);
    }

    public SalesReturn createSalesReturn(SalesReturn salesReturn, Long branchScope) throws IllegalArgumentException {
        // Validate input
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
        if (salesReturn.getDetails() == null || salesReturn.getDetails().isEmpty()) {
            throw new IllegalArgumentException("At least one return detail is required");
        }
        if (branchScope != null
                && !salesReturnRepository.invoiceBelongsToBranch(salesReturn.getInvoiceId(), branchScope)) {
            throw new IllegalArgumentException("Invoice not found in the selected branch");
        }
        
        // Kiểm tra ReturnCode có trùng không
        Optional<SalesReturn> existing = salesReturnRepository.findByReturnCode(salesReturn.getReturnCode());
        if (existing.isPresent()) {
            throw new IllegalArgumentException("ReturnCode already exists: " + salesReturn.getReturnCode());
        }
        
        // Lập phiếu trả
        if (salesReturn.getReturnDate() == null) {
            salesReturn.setReturnDate(LocalDateTime.now());
        }
        salesReturn.setStatus(SalesReturn.SalesReturnStatus.DRAFT);

        // Lưu vào database
        Long id = salesReturnRepository.create(salesReturn);
        if (id != null) {
            salesReturn.setSalesReturnId(id);
            salesReturn.setDetails(salesReturnRepository.findDetailsByReturnId(id));
            return salesReturn;
        }
        
        throw new RuntimeException("Failed to create SalesReturn");
    }
    
    /**
     * UC-BH-07.4: Duyệt phiếu trả
     * 
     * Validation:
     * - Phiếu phải có status = DRAFT
     * - Phiếu phải có ít nhất 1 chi tiết trả
     */
    public SalesReturn approveSalesReturn(Long salesReturnId) throws IllegalArgumentException, IllegalStateException {
        return approveSalesReturn(salesReturnId, null);
    }

    public SalesReturn approveSalesReturn(Long salesReturnId, Long branchScope)
            throws IllegalArgumentException, IllegalStateException {
        if (salesReturnId == null || salesReturnId <= 0) {
            throw new IllegalArgumentException("SalesReturnId must be > 0");
        }
        
        // Lấy phiếu trả
        Optional<SalesReturn> optional = salesReturnRepository.findById(salesReturnId, branchScope);
        if (!optional.isPresent()) {
            throw new IllegalArgumentException("SalesReturn not found with id: " + salesReturnId);
        }
        
        SalesReturn salesReturn = optional.get();
        if (!salesReturn.canApprove()) {
            throw new IllegalStateException("SalesReturn cannot be approved with status: " + salesReturn.getStatus());
        }
        SalesReturn approved = salesReturnRepository.approveWithLoyaltyReversal(salesReturnId, branchScope);
        approved.setDetails(salesReturnRepository.findDetailsByReturnId(salesReturnId));
        return approved;
    }
    
    /**
     * UC-BH-07.5: Hủy phiếu trả
     */
    public SalesReturn cancelSalesReturn(Long salesReturnId, String cancelReason) throws IllegalArgumentException, IllegalStateException {
        return cancelSalesReturn(salesReturnId, cancelReason, null);
    }

    public SalesReturn cancelSalesReturn(Long salesReturnId, String cancelReason, Long branchScope)
            throws IllegalArgumentException, IllegalStateException {
        if (salesReturnId == null || salesReturnId <= 0) {
            throw new IllegalArgumentException("SalesReturnId must be > 0");
        }
        
        // Lấy phiếu trả
        Optional<SalesReturn> optional = salesReturnRepository.findById(salesReturnId, branchScope);
        if (!optional.isPresent()) {
            throw new IllegalArgumentException("SalesReturn not found with id: " + salesReturnId);
        }
        
        SalesReturn salesReturn = optional.get();
        
        // Kiểm tra status
        if (!salesReturn.canCancel()) {
            throw new IllegalStateException("SalesReturn cannot be cancelled with status: " + salesReturn.getStatus());
        }
        
        // Hủy phiếu
        salesReturn.setStatus(SalesReturn.SalesReturnStatus.CANCELLED);
        salesReturn.setNote(cancelReason);
        
        // Cập nhật vào database
        boolean updated = salesReturnRepository.update(salesReturn, branchScope);
        if (!updated) {
            throw new RuntimeException("Failed to cancel SalesReturn");
        }
        
        return salesReturn;
    }
    
    /**
     * UC-BH-07.6: Lấy tất cả phiếu trả của một hóa đơn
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
     * UC-BH-07.7: Lấy tất cả phiếu trả của một user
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
     * UC-BH-07.8: Lấy tất cả phiếu trả có status = DRAFT
     */
    public List<SalesReturn> getDraftSalesReturns() {
        return getDraftSalesReturns(null);
    }

    public List<SalesReturn> getDraftSalesReturns(Long branchScope) {
        List<SalesReturn> returns = salesReturnRepository.findByStatusDraft(branchScope);
        populateDetails(returns);
        return returns;
    }
    
    /**
     * UC-BH-07.9: Xóa phiếu trả
     * 
     * Thường chỉ xóa được phiếu ở trạng thái DRAFT
     */
    public boolean deleteSalesReturn(Long salesReturnId) throws IllegalArgumentException, IllegalStateException {
        return deleteSalesReturn(salesReturnId, null);
    }

    public boolean deleteSalesReturn(Long salesReturnId, Long branchScope)
            throws IllegalArgumentException, IllegalStateException {
        if (salesReturnId == null || salesReturnId <= 0) {
            throw new IllegalArgumentException("SalesReturnId must be > 0");
        }
        
        // Lấy phiếu trả
        Optional<SalesReturn> optional = salesReturnRepository.findById(salesReturnId, branchScope);
        if (!optional.isPresent()) {
            throw new IllegalArgumentException("SalesReturn not found with id: " + salesReturnId);
        }
        
        SalesReturn salesReturn = optional.get();
        
        // Chỉ xóa được phiếu DRAFT
        if (salesReturn.getStatus() != SalesReturn.SalesReturnStatus.DRAFT) {
            throw new IllegalStateException("Can only delete SalesReturn with status DRAFT");
        }
        
        return salesReturnRepository.delete(salesReturnId, branchScope);
    }
    
    /**
     * UC-BH-07.10: Lấy số lượng phiếu trả của một hóa đơn
     */
    private void populateDetails(List<SalesReturn> returns) {
        for (SalesReturn salesReturn : returns) {
            salesReturn.setDetails(salesReturnRepository.findDetailsByReturnId(salesReturn.getSalesReturnId()));
        }
    }

    public int getSalesReturnCountByInvoiceId(Long invoiceId) throws IllegalArgumentException {
        return getSalesReturnCountByInvoiceId(invoiceId, null);
    }

    public int getSalesReturnCountByInvoiceId(Long invoiceId, Long branchScope) throws IllegalArgumentException {
        if (invoiceId == null || invoiceId <= 0) {
            throw new IllegalArgumentException("InvoiceId must be > 0");
        }
        return salesReturnRepository.getCountByInvoiceId(invoiceId, branchScope);
    }
}
