package models.stocktakes;

/**
 * Payload cập nhật số lượng đếm thực tế cho từng lô thuốc trong phiếu kiểm kê.
 */
public class StocktakeItemCountRequest {

    private Long drugId;
    private Long lotId;
    private Integer countedQuantity;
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

    public Integer getCountedQuantity() {
        return countedQuantity;
    }

    public void setCountedQuantity(Integer countedQuantity) {
        this.countedQuantity = countedQuantity;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}