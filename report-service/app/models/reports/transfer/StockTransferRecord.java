package models.reports.transfer;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Ban ghi phieu chuyen kho (theo phieu / dong thuoc chuyen kho) giua chi nhanh nguon va dich.
 * - shippedQuantity: so luong xuat kho nguon
 * - receivedQuantity: so luong thuc nhan tai kho dich (0 neu dang tren duong chuyen)
 */
public class StockTransferRecord {
    private final String transferId;
    private final String transferCode;
    private final Integer sourceBranchId;
    private final String sourceBranchName;
    private final Integer targetBranchId;
    private final String targetBranchName;
    private final Long drugId;
    private final String drugCode;
    private final String drugName;
    private final String unit;
    private final String lotNumber;
    private final long shippedQuantity;
    private final long receivedQuantity;
    private final BigDecimal unitCost;
    private final Instant shippedAt;
    private final Instant receivedAt;
    private final String note;

    public StockTransferRecord(
            String transferId,
            String transferCode,
            Integer sourceBranchId,
            String sourceBranchName,
            Integer targetBranchId,
            String targetBranchName,
            Long drugId,
            String drugCode,
            String drugName,
            String unit,
            String lotNumber,
            long shippedQuantity,
            long receivedQuantity,
            BigDecimal unitCost,
            Instant shippedAt,
            Instant receivedAt,
            String note
    ) {
        this.transferId = transferId;
        this.transferCode = transferCode;
        this.sourceBranchId = sourceBranchId;
        this.sourceBranchName = sourceBranchName;
        this.targetBranchId = targetBranchId;
        this.targetBranchName = targetBranchName;
        this.drugId = drugId;
        this.drugCode = drugCode;
        this.drugName = drugName;
        this.unit = unit;
        this.lotNumber = lotNumber;
        this.shippedQuantity = shippedQuantity;
        this.receivedQuantity = receivedQuantity;
        this.unitCost = unitCost;
        this.shippedAt = shippedAt;
        this.receivedAt = receivedAt;
        this.note = note;
    }

    public String getTransferId() { return transferId; }
    public String getTransferCode() { return transferCode; }
    public Integer getSourceBranchId() { return sourceBranchId; }
    public String getSourceBranchName() { return sourceBranchName; }
    public Integer getTargetBranchId() { return targetBranchId; }
    public String getTargetBranchName() { return targetBranchName; }
    public Long getDrugId() { return drugId; }
    public String getDrugCode() { return drugCode; }
    public String getDrugName() { return drugName; }
    public String getUnit() { return unit; }
    public String getLotNumber() { return lotNumber; }
    public long getShippedQuantity() { return shippedQuantity; }
    public long getReceivedQuantity() { return receivedQuantity; }
    public BigDecimal getUnitCost() { return unitCost; }
    public Instant getShippedAt() { return shippedAt; }
    public Instant getReceivedAt() { return receivedAt; }
    public String getNote() { return note; }
}