package models.reports.expiry;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Dai dien thong tin ton kho theo tung lo thuoc (batch/lot) de kiem tra het han / can date
 * va tinh gia tri ton that theo don gia von (unitCost).
 */
public class DrugBatchStock {
    private final String batchId;
    private final Integer branchId;
    private final String branchName;
    private final Long drugId;
    private final String drugCode;
    private final String drugName;
    private final String unit;
    private final String lotNumber;
    private final LocalDate expiryDate;
    private final long quantity;
    private final BigDecimal unitCost;

    public DrugBatchStock(
            String batchId,
            Integer branchId,
            String branchName,
            Long drugId,
            String drugCode,
            String drugName,
            String unit,
            String lotNumber,
            LocalDate expiryDate,
            long quantity,
            BigDecimal unitCost
    ) {
        this.batchId = batchId;
        this.branchId = branchId;
        this.branchName = branchName;
        this.drugId = drugId;
        this.drugCode = drugCode;
        this.drugName = drugName;
        this.unit = unit;
        this.lotNumber = lotNumber;
        this.expiryDate = expiryDate;
        this.quantity = quantity;
        this.unitCost = unitCost;
    }

    public String getBatchId() { return batchId; }
    public Integer getBranchId() { return branchId; }
    public String getBranchName() { return branchName; }
    public Long getDrugId() { return drugId; }
    public String getDrugCode() { return drugCode; }
    public String getDrugName() { return drugName; }
    public String getUnit() { return unit; }
    public String getLotNumber() { return lotNumber; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public long getQuantity() { return quantity; }
    public BigDecimal getUnitCost() { return unitCost; }
}