package models.fefo;

import java.util.ArrayList;
import java.util.List;

/**
 * Payload yêu cầu trừ tồn kho theo FEFO từ Sales Service (BE-37).
 */
public class FefoDeductRequest {

    private Long branchId;
    // Mã chứng từ / đơn hàng từ Sales Service (dùng để truy vết và hoàn tồn)
    private String referenceCode;
    private Long actorId;
    private String note;
    private List<FefoItemRequest> items = new ArrayList<>();

    public Long getBranchId() { return branchId; }
    public void setBranchId(Long branchId) { this.branchId = branchId; }
    public String getReferenceCode() { return referenceCode; }
    public void setReferenceCode(String referenceCode) { this.referenceCode = referenceCode; }
    public Long getActorId() { return actorId; }
    public void setActorId(Long actorId) { this.actorId = actorId; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public List<FefoItemRequest> getItems() { return items; }
    public void setItems(List<FefoItemRequest> items) { this.items = items; }
}