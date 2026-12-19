package models.internal;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.sql.Date;

/**
 * Một dòng thuốc trong phiếu nhập từ Purchase Service.
 */
public class PurchaseReceiptItem {
    
    @JsonProperty("detailId")
    private long detailId;
    
    @JsonProperty("drugId")
    private int drugId;
    
    @JsonProperty("lotNumber")
    private String lotNumber;
    
    @JsonProperty("manufactureDate")
    private String manufactureDate; // yyyy-MM-dd format
    
    @JsonProperty("expiryDate")
    private String expiryDate; // yyyy-MM-dd format
    
    @JsonProperty("quantityBase")
    private BigDecimal quantityBase;
    
    @JsonProperty("unitCostBase")
    private BigDecimal unitCostBase;
    
    // Constructors
    
    public PurchaseReceiptItem() {
    }
    
    public PurchaseReceiptItem(long detailId, int drugId, String lotNumber,
                               String manufactureDate, String expiryDate,
                               BigDecimal quantityBase, BigDecimal unitCostBase) {
        this.detailId = detailId;
        this.drugId = drugId;
        this.lotNumber = lotNumber;
        this.manufactureDate = manufactureDate;
        this.expiryDate = expiryDate;
        this.quantityBase = quantityBase;
        this.unitCostBase = unitCostBase;
    }
    
    // Getters and Setters
    
    public long getDetailId() {
        return detailId;
    }
    
    public void setDetailId(long detailId) {
        this.detailId = detailId;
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
    
    public String getManufactureDate() {
        return manufactureDate;
    }
    
    public void setManufactureDate(String manufactureDate) {
        this.manufactureDate = manufactureDate;
    }
    
    public String getExpiryDate() {
        return expiryDate;
    }
    
    public void setExpiryDate(String expiryDate) {
        this.expiryDate = expiryDate;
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
    
    // Helper methods
    
    public Date getManufactureDateAsSqlDate() {
        return manufactureDate != null ? Date.valueOf(manufactureDate) : null;
    }
    
    public Date getExpiryDateAsSqlDate() {
        return expiryDate != null ? Date.valueOf(expiryDate) : null;
    }
    
    // Validation
    
    public void validate() {
        if (detailId <= 0) {
            throw new IllegalArgumentException("detailId must be positive");
        }
        if (drugId <= 0) {
            throw new IllegalArgumentException("drugId must be positive");
        }
        if (lotNumber == null || lotNumber.trim().isEmpty()) {
            throw new IllegalArgumentException("lotNumber is required");
        }
        if (expiryDate == null || expiryDate.trim().isEmpty()) {
            throw new IllegalArgumentException("expiryDate is required");
        }
        if (quantityBase == null || quantityBase.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("quantityBase must be positive");
        }
        if (unitCostBase == null || unitCostBase.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("unitCostBase must be non-negative");
        }
        
        // Validate date format
        try {
            if (manufactureDate != null && !manufactureDate.isEmpty()) {
                Date.valueOf(manufactureDate);
            }
            Date.valueOf(expiryDate);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid date format. Expected: yyyy-MM-dd");
        }
    }
    
    @Override
    public String toString() {
        return "PurchaseReceiptItem{" +
                "detailId=" + detailId +
                ", drugId=" + drugId +
                ", lotNumber='" + lotNumber + '\'' +
                ", expiryDate='" + expiryDate + '\'' +
                ", quantityBase=" + quantityBase +
                ", unitCostBase=" + unitCostBase +
                '}';
    }
}
