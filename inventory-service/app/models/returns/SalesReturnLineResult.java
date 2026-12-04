package models.returns;

/**
 * Ket qua xu ly hoan ton cho tung dong thuoc: so luong hoan, ton truoc/sau va ma but toan ledger.
 */
public class SalesReturnLineResult {
    private final Long drugId;
    private final String drugCode;
    private final String drugName;
    private final String lotNumber;
    private final long returnedQuantity;
    private final long balanceBefore;
    private final long balanceAfter;
    private final String ledgerId;

    public SalesReturnLineResult(
            Long drugId,
            String drugCode,
            String drugName,
            String lotNumber,
            long returnedQuantity,
            long balanceBefore,
            long balanceAfter,
            String ledgerId
    ) {
        this.drugId = drugId;
        this.drugCode = drugCode;
        this.drugName = drugName;
        this.lotNumber = lotNumber;
        this.returnedQuantity = returnedQuantity;
        this.balanceBefore = balanceBefore;
        this.balanceAfter = balanceAfter;
        this.ledgerId = ledgerId;
    }

    public Long getDrugId() { return drugId; }
    public String getDrugCode() { return drugCode; }
    public String getDrugName() { return drugName; }
    public String getLotNumber() { return lotNumber; }
    public long getReturnedQuantity() { return returnedQuantity; }
    public long getBalanceBefore() { return balanceBefore; }
    public long getBalanceAfter() { return balanceAfter; }
    public String getLedgerId() { return ledgerId; }
}