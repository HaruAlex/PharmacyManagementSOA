package models.reports.inventory;

import java.time.Instant;

/**
 * Một dòng biến động tồn kho theo chi nhánh, thuốc, lô và thời điểm phát sinh.
 */
public class StockLedgerEntry {
    private final String movementId;
    private final Integer branchId;
    private final String branchName;
    private final Long drugId;
    private final String drugCode;
    private final String drugName;
    private final String unit;
    private final String lotNumber;
    private final StockMovementType movementType;
    private final long quantity;
    private final Instant occurredAt;
    private final String referenceCode;
    private final String note;

    public StockLedgerEntry(
            String movementId,
            Integer branchId,
            String branchName,
            Long drugId,
            String drugCode,
            String drugName,
            String unit,
            String lotNumber,
            StockMovementType movementType,
            long quantity,
            Instant occurredAt,
            String referenceCode,
            String note
    ) {
        this.movementId = movementId;
        this.branchId = branchId;
        this.branchName = branchName;
        this.drugId = drugId;
        this.drugCode = drugCode;
        this.drugName = drugName;
        this.unit = unit;
        this.lotNumber = lotNumber;
        this.movementType = movementType;
        this.quantity = quantity;
        this.occurredAt = occurredAt;
        this.referenceCode = referenceCode;
        this.note = note;
    }

    public String getMovementId() { return movementId; }
    public Integer getBranchId() { return branchId; }
    public String getBranchName() { return branchName; }
    public Long getDrugId() { return drugId; }
    public String getDrugCode() { return drugCode; }
    public String getDrugName() { return drugName; }
    public String getUnit() { return unit; }
    public String getLotNumber() { return lotNumber; }
    public StockMovementType getMovementType() { return movementType; }
    public long getQuantity() { return quantity; }
    public Instant getOccurredAt() { return occurredAt; }
    public String getReferenceCode() { return referenceCode; }
    public String getNote() { return note; }

    /**
     * Số lượng có dấu (+ nhập / - xuất) dùng tính tồn đầu kỳ.
     */
    public long getSignedQuantity() {
        return movementType.isInbound() ? quantity : -quantity;
    }
}