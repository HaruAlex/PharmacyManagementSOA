package models.stocktakes;

/**
 * Chi tiết từng lô thuốc trong phiếu kiểm kê.
 * Lưu cả tồn sổ sách (systemQuantity), tồn thực tế (countedQuantity) và chênh lệch (discrepancy).
 */
public class StocktakeItem {

    private Long id;
    private Long stocktakeId;        // ID phiếu kiểm kê cha
    private Long drugId;             // ID thuốc
    private Long lotId;              // ID lô thuốc
    private String lotNumber;        // Số lô
    private int systemQuantity;      // Tồn kho trên hệ thống tại thời điểm kiểm kê
    private Integer countedQuantity;   // Số lượng đếm thực tế (null nếu chưa nhập đếm)
    private int discrepancy;         // Chênh lệch = countedQuantity - systemQuantity
    private String reason;           // Lý do chênh lệch (nếu có)

    public StocktakeItem() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getStocktakeId() {
        return stocktakeId;
    }

    public void setStocktakeId(Long stocktakeId) {
        this.stocktakeId = stocktakeId;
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

    public int getSystemQuantity() {
        return systemQuantity;
    }

    public void setSystemQuantity(int systemQuantity) {
        this.systemQuantity = systemQuantity;
    }

    public Integer getCountedQuantity() {
        return countedQuantity;
    }

    public void setCountedQuantity(Integer countedQuantity) {
        this.countedQuantity = countedQuantity;
    }

    public int getDiscrepancy() {
        return discrepancy;
    }

    public void setDiscrepancy(int discrepancy) {
        this.discrepancy = discrepancy;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}