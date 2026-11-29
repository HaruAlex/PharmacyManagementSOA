package models.fefo;

import java.util.ArrayList;
import java.util.List;

/**
 * Payload yêu cầu hoàn tồn kho khi hủy đơn hoặc khách trả thuốc (BE-37).
 */
public class FefoRestoreRequest {

    private Long branchId;
    // Mã chứng từ / đơn hàng đã trừ tồn trước đó
    private String referenceCode;
    private Long actorId;
    private String reason;
    // Có thể bỏ trống nếu muốn tự động hoàn lại toàn bộ số lượng đã trừ của referenceCode
    private List<FefoItemRequest> items = new ArrayList<>();

    public Long getBranchId() { return branchId; }
    public void setBranchId(Long branchId) { this.branchId = branchId; }
    public String getReferenceCode() { return referenceCode; }
    public void setReferenceCode(String referenceCode) { this.referenceCode = referenceCode; }
    public Long getActorId() { return actorId; }
    public void setActorId(Long actorId) { this.actorId = actorId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public List<FefoItemRequest> getItems() { return items; }
    public void setItems(List<FefoItemRequest> items) { this.items = items; }
}