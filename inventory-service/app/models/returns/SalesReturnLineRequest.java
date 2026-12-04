package models.returns;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Thong tin tung dong thuoc khach tra / hoan lai tu don hang Sales.
 */
public class SalesReturnLineRequest {
    private Long drugId;
    private String drugCode;
    private String drugName;
    private String unit;
    private String lotNumber;
    private LocalDate expiryDate;
    private long quantity;
    private BigDecimal unitCost;
    private String reason;

    public SalesReturnLineRequest() {
    }

    public SalesReturnLineRequest(
            Long drugId,
            String drugCode,
            String drugName,
            String unit,
            String lotNumber,
            LocalDate expiryDate,
            long quantity,
            BigDecimal unitCost,
            String reason
    ) {
        this.drugId = drugId;
        this.drugCode = drugCode;
        this.drugName = drugName;
        this.unit = unit;
        this.lotNumber = lotNumber;
        this.expiryDate = expiryDate;
        this.quantity = quantity;
        this.unitCost = unitCost;
        this.reason = reason;
    }

    public Long getDrugId() { return drugId; }
    public void setDrugId(Long drugId) { this.drugId = drugId; }
    public String getDrugCode() { return drugCode; }
    public void setDrugCode(String drugCode) { this.drugCode = drugCode; }
    public String getDrugName() { return drugName; }
    public void setDrugName(String drugName) { this.drugName = drugName; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public String getLotNumber() { return lotNumber; }
    public void setLotNumber(String lotNumber) { this.lotNumber = lotNumber; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public long getQuantity() { return quantity; }
    public void setQuantity(long quantity) { this.quantity = quantity; }
    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}