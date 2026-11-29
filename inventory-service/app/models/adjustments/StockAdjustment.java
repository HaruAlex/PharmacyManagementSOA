package models.adjustments;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Phiếu điều chỉnh tồn kho theo chi nhánh (BE-34).
 */
public class StockAdjustment {

    // Trạng thái chờ duyệt / đang xử lý
    public static final String STATUS_PENDING = "CHO_DUYET";
    // Trạng thái đã duyệt và đã cập nhật tồn kho
    public static final String STATUS_APPROVED = "DA_DUYET";
    // Trạng thái đã hủy phiếu
    public static final String STATUS_CANCELLED = "DA_HUY";

    private Long id;
    // Mã phiếu điều chỉnh, ví dụ: DC-20261129-0001
    private String adjustmentCode;
    private Long branchId;
    private String status;
    private String reason;
    private String note;
    private Long createdBy;
    private Long approvedBy;
    private Instant createdAt;
    private Instant approvedAt;
    private List<StockAdjustmentItem> items = new ArrayList<>();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getAdjustmentCode() {
        return adjustmentCode;
    }

    public void setAdjustmentCode(String adjustmentCode) {
        this.adjustmentCode = adjustmentCode;
    }

    public Long getBranchId() {
        return branchId;
    }

    public void setBranchId(Long branchId) {
        this.branchId = branchId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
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

    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
    }

    public Long getApprovedBy() {
        return approvedBy;
    }

    public void setApprovedBy(Long approvedBy) {
        this.approvedBy = approvedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getApprovedAt() {
        return approvedAt;
    }

    public void setApprovedAt(Instant approvedAt) {
        this.approvedAt = approvedAt;
    }

    public List<StockAdjustmentItem> getItems() {
        return items;
    }

    public void setItems(List<StockAdjustmentItem> items) {
        this.items = items;
    }
}