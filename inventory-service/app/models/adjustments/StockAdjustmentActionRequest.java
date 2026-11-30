package models.adjustments;

/**
 * Payload khi duyệt hoặc hủy phiếu điều chỉnh tồn kho.
 */
public class StockAdjustmentActionRequest {

    private Long actorId;
    private String reason;

    public Long getActorId() { return actorId; }
    public void setActorId(Long actorId) { this.actorId = actorId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}