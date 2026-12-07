package models.disposals;

import java.time.Instant;

/**
 * [BE-74] Chi tiết từng dòng lô thuốc trong phiếu hủy (DisposalDetails).
 * Lưu thông tin lô thuốc, số lượng hủy, lý do hết hạn / hư hỏng và tồn kho trước/sau khi hủy.
 */
public class DisposalDetail {

    public static final String REASON_EXPIRED = "HET_HAN";
    public static final String REASON_DAMAGED = "HU_HONG";

    private Long id;
    private Long disposalId;       // ID phiếu hủy cha (Disposals.id)
    private Long drugId;           // ID thuốc
    private Long lotId;            // ID lô thuốc
    private String lotNumber;      // Số lô thuốc
    private Integer beforeQuantity; // Tồn kho hiện tại của lô trước khi hủy
    private int quantity;          // Số lượng hủy (> 0)
    private Integer afterQuantity; // Tồn kho sau khi hủy = beforeQuantity - quantity
    private String disposalReason; // Lý do hủy dòng (HET_HAN / HU_HONG hoặc mô tả chi tiết)
    private String note;           // Ghi chú thêm cho dòng hủy
    private Instant createdAt;     // Thời điểm tạo dòng chi tiết

    public DisposalDetail() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getDisposalId() {
        return disposalId;
    }

    public void setDisposalId(Long disposalId) {
        this.disposalId = disposalId;
    }

    public Long getDrugId() {
        return drugId;
    }

    public void setDrugId(Long drugId) {
        this.drugId = drugId;
    }

    public Long getLotId() {
        return lotId;
    }

    public void setLotId(Long lotId) {
        this.lotId = lotId;
    }

    public String getLotNumber() {
        return lotNumber;
    }

    public void setLotNumber(String lotNumber) {
        this.lotNumber = lotNumber;
    }

    public Integer getBeforeQuantity() {
        return beforeQuantity;
    }

    public void setBeforeQuantity(Integer beforeQuantity) {
        this.beforeQuantity = beforeQuantity;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public Integer getAfterQuantity() {
        return afterQuantity;
    }

    public void setAfterQuantity(Integer afterQuantity) {
        this.afterQuantity = afterQuantity;
    }

    public String getDisposalReason() {
        return disposalReason;
    }

    public void setDisposalReason(String disposalReason) {
        this.disposalReason = disposalReason;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}