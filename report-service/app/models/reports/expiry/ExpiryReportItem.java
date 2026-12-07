package models.reports.expiry;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Mot dong ket qua ban giao trong danh sach thuoc het han / can date (BE-102).
 * Bao gom so ngay con lai so voi moc asOfDate, trang thai va gia tri ton that (lossAmount).
 */
public class ExpiryReportItem {
    private final String batchId;
    private final Integer branchId;
    private final String branchName;
    private final Long drugId;
    private final String drugCode;
    private final String drugName;
    private final String unit;
    private final String lotNumber;
    private final LocalDate expiryDate;
    private final long daysRemaining;
    private final ExpiryStatus status;
    private final long quantity;
    private final BigDecimal unitCost;
    private final BigDecimal lossAmount;

    public ExpiryReportItem(
            String batchId,
            Integer branchId,
            String branchName,
            Long drugId,
            String drugCode,
            String drugName,
            String unit,
            String lotNumber,
            LocalDate expiryDate,
            long daysRemaining,
            ExpiryStatus status,
            long quantity,
            BigDecimal unitCost,
            BigDecimal lossAmount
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
        this.daysRemaining = daysRemaining;
        this.status = status;
        this.quantity = quantity;
        this.unitCost = unitCost;
        this.lossAmount = lossAmount;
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
    public long getDaysRemaining() { return daysRemaining; }
    public ExpiryStatus getStatus() { return status; }
    public long getQuantity() { return quantity; }
    public BigDecimal getUnitCost() { return unitCost; }
    public BigDecimal getLossAmount() { return lossAmount; }
}