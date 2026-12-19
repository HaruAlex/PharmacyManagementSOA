package models.internal;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

/**
 * Thông tin về tồn đã được trừ.
 */
public class StockReducedInfo {
    
    @JsonProperty("lotId")
    private long lotId;
    
    @JsonProperty("drugId")
    private int drugId;
    
    @JsonProperty("lotNumber")
    private String lotNumber;
    
    @JsonProperty("quantityReduced")
    private BigDecimal quantityReduced;
    
    @JsonProperty("remainingQuantity")
    private BigDecimal remainingQuantity;
    
    // Constructors
    
    public StockReducedInfo() {
    }
    
    public StockReducedInfo(long lotId, int drugId, String lotNumber,
                           BigDecimal quantityReduced, BigDecimal remainingQuantity) {
        this.lotId = lotId;
        this.drugId = drugId;
        this.lotNumber = lotNumber;
        this.quantityReduced = quantityReduced;
        this.remainingQuantity = remainingQuantity;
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
    
    public BigDecimal getQuantityReduced() {
        return quantityReduced;
    }
    
    public void setQuantityReduced(BigDecimal quantityReduced) {
        this.quantityReduced = quantityReduced;
    }
    
    public BigDecimal getRemainingQuantity() {
        return remainingQuantity;
    }
    
    public void setRemainingQuantity(BigDecimal remainingQuantity) {
        this.remainingQuantity = remainingQuantity;
    }
    
    @Override
    public String toString() {
        return "StockReducedInfo{" +
                "lotId=" + lotId +
                ", drugId=" + drugId +
                ", lotNumber='" + lotNumber + '\'' +
                ", quantityReduced=" + quantityReduced +
                ", remainingQuantity=" + remainingQuantity +
                '}';
    }
}
