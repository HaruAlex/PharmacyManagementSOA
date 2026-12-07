package models.reports.transfer;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Mot dong ket qua ban giao trong bao cao chuyen kho (BE-103).
 * The hien day du thong tin phieu, so luong hang dang chuyen va so luong/gia tri chenh lech.
 */
public class StockTransferReportItem {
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
    private final long inTransitQuantity;
    private final long discrepancyQuantity;
    private final BigDecimal unitCost;
    private final BigDecimal discrepancyValue;
    private final TransferReportStatus status;
    private final Instant shippedAt;
    private final Instant receivedAt;

    public StockTransferReportItem(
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
            long inTransitQuantity,
            long discrepancyQuantity,
            BigDecimal unitCost,
            BigDecimal discrepancyValue,
            TransferReportStatus status,
            Instant shippedAt,
            Instant receivedAt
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
        this.inTransitQuantity = inTransitQuantity;
        this.discrepancyQuantity = discrepancyQuantity;
        this.unitCost = unitCost;
        this.discrepancyValue = discrepancyValue;
        this.status = status;
        this.shippedAt = shippedAt;
        this.receivedAt = receivedAt;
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
    public long getInTransitQuantity() { return inTransitQuantity; }
    public long getDiscrepancyQuantity() { return discrepancyQuantity; }
    public BigDecimal getUnitCost() { return unitCost; }
    public BigDecimal getDiscrepancyValue() { return discrepancyValue; }
    public TransferReportStatus getStatus() { return status; }
    public Instant getShippedAt() { return shippedAt; }
    public Instant getReceivedAt() { return receivedAt; }
}