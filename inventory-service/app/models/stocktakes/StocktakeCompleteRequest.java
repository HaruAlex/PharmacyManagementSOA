package models.stocktakes;

/**
 * Payload xác nhận hoàn tất / chốt phiếu kiểm kê và cân bằng tồn kho.
 */
public class StocktakeCompleteRequest {

    private Long completedBy;
    private String note;

    public Long getCompletedBy() {
        return completedBy;
    }

    public void setCompletedBy(Long completedBy) {
        this.completedBy = completedBy;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}