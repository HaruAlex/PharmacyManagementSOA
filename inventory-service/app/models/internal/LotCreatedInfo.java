package models.internal;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

/**
 * Thông tin về lô đã được tạo/cập nhật.
 */
public class LotCreatedInfo {
    
    @JsonProperty("lotId")
    private long lotId;
    
    @JsonProperty("drugId")
    private int drugId;
    
    @JsonProperty("lotNumber")
    private String lotNumber;
    
    @JsonProperty("quantityAdded")
    private BigDecimal quantityAdded;
    
    @JsonProperty("newStock")
    private BigDecimal newStock;
    
    @JsonProperty("action")
    private String action; // "CREATED" or "UPDATED"
    
    // Constructors
    
    public LotCreatedInfo() {
    }
    
    public LotCreatedInfo(long lotId, int drugId, String lotNumber, 
                         BigDecimal quantityAdded, BigDecimal newStock, String action) {
        this.lotId = lotId;
        this.drugId = drugId;
        this.lotNumber = lotNumber;
        this.quantityAdded = quantityAdded;
        this.newStock = newStock;
        this.action = action;
    }
    
    // Getters and Setters
    
    public long getLotId() {
        return lotId;
    }
    
    public void setLotId(long lotId) {
        this.lotId = lotId;
    }
    
    public int getDrugId() {
        return drugId;
    }
    
    public void setDrugId(int drugId) {
        this.drugId = drugId;
    }
    
    public String getLotNumber() {
        return lotNumber;
    }
    
    public void setLotNumber(String lotNumber) {
        this.lotNumber = lotNumber;
    }
    
    public BigDecimal getQuantityAdded() {
        return quantityAdded;
    }
    
    public void setQuantityAdded(BigDecimal quantityAdded) {
        this.quantityAdded = quantityAdded;
    }
    
    public BigDecimal getNewStock() {
        return newStock;
    }
    
    public void setNewStock(BigDecimal newStock) {
        this.newStock = newStock;
    }
    
    public String getAction() {
        return action;
    }
    
    public void setAction(String action) {
        this.action = action;
    }
    
    @Override
    public String toString() {
        return "LotCreatedInfo{" +
                "lotId=" + lotId +
                ", drugId=" + drugId +
                ", lotNumber='" + lotNumber + '\'' +
                ", quantityAdded=" + quantityAdded +
                ", newStock=" + newStock +
                ", action='" + action + '\'' +
                '}';
    }
}
