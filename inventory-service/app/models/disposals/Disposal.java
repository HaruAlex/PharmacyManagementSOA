package models.disposals;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * [BE-74] Entity phiếu hủy thuốc hết hạn hoặc hư hỏng (Disposals).
 * Chứa thông tin header phiếu hủy và danh sách DisposalDetails.
 */
public class Disposal {

    public static final String STATUS_COMPLETED = "APPROVED";
    public static final String STATUS_MARKED_DISPOSED = "COMPLETED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    private Long id;
    private String disposalCode;                  // Mã phiếu hủy (VD: HUY-20261204-...)
    private Long branchId;                        // ID chi nhánh / kho thực hiện hủy
    private String reason;                          // Lý do tổng quát (hết hạn / hư hỏng)
    private String note;                            // Ghi chú biên bản hủy
    private String status;                          // Trạng thái phiếu hủy
    private int totalQuantity;                    // Tổng số lượng thuốc hủy trên phiếu
    private Long createdBy;                       // ID người lập phiếu hủy
    private Instant createdAt;                      // Thời điểm lập phiếu hủy
    private List<DisposalDetail> details = new ArrayList<>(); // Danh sách DisposalDetails

    public Disposal() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getDisposalCode() {
        return disposalCode;
    }

    public void setDisposalCode(String disposalCode) {
        this.disposalCode = disposalCode;
    }

    public Long getBranchId() {
        return branchId;
    }

    public void setBranchId(Long branchId) {
        this.branchId = branchId;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getTotalQuantity() {
        return totalQuantity;
    }

    public void setTotalQuantity(int totalQuantity) {
        this.totalQuantity = totalQuantity;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public List<DisposalDetail> getDetails() {
        return details;
    }

    public void setDetails(List<DisposalDetail> details) {
        this.details = details != null ? details : new ArrayList<>();
    }
}