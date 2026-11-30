package models.fefo;

import java.time.LocalDate;

/**
 * Chi tiết phân bổ số lượng trừ hoặc hoàn trên từng lô thuốc cụ thể (BE-37).
 */
public class FefoLotAllocation {

    private Long drugId;
    private String drugName;
    private Long lotId;
    private String lotNumber;
    private LocalDate expiryDate;
    // Số lượng đã trừ hoặc đã hoàn trên lô này
    private int quantity;
    // Tồn kho còn lại của lô sau thao tác
    private int remainingQuantityAfter;

    public Long getDrugId() { return drugId; }
    public void setDrugId(Long drugId) { this.drugId = drugId; }
    public String getDrugName() { return drugName; }
    public void setDrugName(String drugName) { this.drugName = drugName; }
    public Long getLotId() { return lotId; }
    public void setLotId(Long lotId) { this.lotId = lotId; }
    public String getLotNumber() { return lotNumber; }
    public void setLotNumber(String lotNumber) { this.lotNumber = lotNumber; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public int getRemainingQuantityAfter() { return remainingQuantityAfter; }
    public void setRemainingQuantityAfter(int remainingQuantityAfter) { this.remainingQuantityAfter = remainingQuantityAfter; }
}