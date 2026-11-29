package models.adjustments;

import java.util.ArrayList;
import java.util.List;

/**
 * Payload tạo mới phiếu điều chỉnh tồn kho (BE-34).
 */
public class StockAdjustmentCreateRequest {

    private Long branchId;
    private Long createdBy;
    private String reason;
    private String note;
    private List<StockAdjustmentItemRequest> items = new ArrayList<>();

    public Long getBranchId() {
        return branchId;
    }

    public void setBranchId(Long branchId) {
        this.branchId = branchId;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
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

    public List<StockAdjustmentItemRequest> getItems() {
        return items;
    }

    public void setItems(List<StockAdjustmentItemRequest> items) {
        this.items = items;
    }
}