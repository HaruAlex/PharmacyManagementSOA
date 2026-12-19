package models.internal;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

/**
 * Một dòng thuốc trong phiếu trả nhà cung cấp.
 */
public class SupplierReturnItem {
    
    @JsonProperty("lotId")
    private long lotId;
    
    @JsonProperty("drugId")
    private int drugId;
    
    @JsonProperty("quantityBase")
    private BigDecimal quantityBase;
    
    @JsonProperty("unitCostBase")
    private BigDecimal unitCostBase;
    
    // Constructors
    
    public SupplierReturnItem() {
    }
    
    public SupplierReturnItem(long lotId, int drugId, BigDecimal quantityBase, BigDecimal unitCostBase) {
        this.lotId = lotId;
        this.drugId = drugId;
        this.quantityBase = quantityBase;
        this.unitCostBase = unitCostBase;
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
    
    public BigDecimal getQuantityBase() {
        return quantityBase;
    }
    
    public void setQuantityBase(BigDecimal quantityBase) {
        this.quantityBase = quantityBase;
    }
    
    public BigDecimal getUnitCostBase() {
        return unitCostBase;
    }
    
    public void setUnitCostBase(BigDecimal unitCostBase) {
        this.unitCostBase = unitCostBase;
    }
    
    // Validation
    
    public void validate() {
        if (lotId <= 0) {
            throw new IllegalArgumentException("lotId must be positive");
        }
        if (drugId <= 0) {
            throw new IllegalArgumentException("drugId must be positive");
        }
        if (quantityBase == null || quantityBase.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("quantityBase must be positive");
        }
        if (unitCostBase == null || unitCostBase.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("unitCostBase must be non-negative");
        }
    }
    
    @Override
    public String toString() {
        return "SupplierReturnItem{" +
                "lotId=" + lotId +
                ", drugId=" + drugId +
                ", quantityBase=" + quantityBase +
                ", unitCostBase=" + unitCostBase +
                '}';
    }
}
