package models.adjustments;

/**
 * Payload cho từng dòng thuốc/lô khi tạo phiếu điều chỉnh tồn kho.
 */
public class StockAdjustmentItemRequest {

    private Long drugId;
    private Long lotId;
    private String lotNumber;
    // Số lượng điều chỉnh (không được bằng 0; âm = giảm, dương = tăng)
    private int adjustmentQuantity;
    private String reason;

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

    public int getAdjustmentQuantity() {
        return adjustmentQuantity;
    }

    public void setAdjustmentQuantity(int adjustmentQuantity) {
        this.adjustmentQuantity = adjustmentQuantity;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}