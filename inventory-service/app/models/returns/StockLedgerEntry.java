package models.returns;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * But toan so cai ton kho (Stock Ledger) ghi nhan bien dong hoan ton tu Sales.
 */
public class StockLedgerEntry {
    private final String ledgerId;
    private final String movementType;
    private final String referenceType;
    private final String referenceId;
    private final Integer branchId;
    private final Long drugId;
    private final String drugCode;
    private final String drugName;
    private final String lotNumber;
    private final BigDecimal quantityDelta;
    private final BigDecimal balanceBefore;
    private final BigDecimal balanceAfter;
    private final BigDecimal unitCost;
    private final String performedBy;
    private final Instant createdAt;
    private final String note;

    public StockLedgerEntry(
            String ledgerId,
            String movementType,
            String referenceType,
            String referenceId,
            Integer branchId,
            Long drugId,
            String drugCode,
            String drugName,
            String lotNumber,
            BigDecimal quantityDelta,
            BigDecimal balanceBefore,
            BigDecimal balanceAfter,
            BigDecimal unitCost,
            String performedBy,
            Instant createdAt,
            String note
    ) {
        this.ledgerId = ledgerId;
        this.movementType = movementType;
        this.referenceType = referenceType;
        this.referenceId = referenceId;
        this.branchId = branchId;
        this.drugId = drugId;
        this.drugCode = drugCode;
        this.drugName = drugName;
        this.lotNumber = lotNumber;
        this.quantityDelta = quantityDelta;
        this.balanceBefore = balanceBefore;
        this.balanceAfter = balanceAfter;
        this.unitCost = unitCost;
        this.performedBy = performedBy;
        this.createdAt = createdAt;
        this.note = note;
    }

    public String getLedgerId() { return ledgerId; }
    public String getMovementType() { return movementType; }
    public String getReferenceType() { return referenceType; }
    public String getReferenceId() { return referenceId; }
    public Integer getBranchId() { return branchId; }
    public Long getDrugId() { return drugId; }
    public String getDrugCode() { return drugCode; }
    public String getDrugName() { return drugName; }
    public String getLotNumber() { return lotNumber; }
    public BigDecimal getQuantityDelta() { return quantityDelta; }
    public BigDecimal getBalanceBefore() { return balanceBefore; }
    public BigDecimal getBalanceAfter() { return balanceAfter; }
    public BigDecimal getUnitCost() { return unitCost; }
    public String getPerformedBy() { return performedBy; }
    public Instant getCreatedAt() { return createdAt; }
    public String getNote() { return note; }
}