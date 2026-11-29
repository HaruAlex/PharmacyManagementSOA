package models.alerts;

/**
 * Payload thao tác xử lý hoặc bỏ qua cảnh báo tồn tối thiểu (BE-35).
 */
public class LowStockActionRequest {

    private Long actorId;
    private String note;

    public Long getActorId() { return actorId; }
    public void setActorId(Long actorId) { this.actorId = actorId; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}