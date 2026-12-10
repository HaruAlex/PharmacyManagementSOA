package models.returns;

import java.math.BigDecimal;

/**
 * Ket qua xu ly hoan ton cho tung dong thuoc: so luong hoan, ton truoc/sau va ma but toan ledger.
 */
public class SalesReturnLineResult {
    private final Long invoiceDetailLotId;
    private final Long drugId;
    private final String drugCode;
    private final String drugName;
    private final String lotNumber;
    private final BigDecimal returnedQuantity;
    private final BigDecimal balanceBefore;
    private final BigDecimal balanceAfter;
    private final String ledgerId;

    public SalesReturnLineResult(
            Long invoiceDetailLotId,
            Long drugId,
            String drugCode,
            String drugName,
            String lotNumber,
            BigDecimal returnedQuantity,
            BigDecimal balanceBefore,
            BigDecimal balanceAfter,
            String ledgerId
    ) {
        this.invoiceDetailLotId = invoiceDetailLotId;
        this.drugId = drugId;
        this.drugCode = drugCode;
        this.drugName = drugName;
        this.lotNumber = lotNumber;
        this.returnedQuantity = returnedQuantity;
        this.balanceBefore = balanceBefore;
        this.balanceAfter = balanceAfter;
        this.ledgerId = ledgerId;
    }

    public Long getInvoiceDetailLotId() { return invoiceDetailLotId; }
    public Long getDrugId() { return drugId; }
    public String getDrugCode() { return drugCode; }
    public String getDrugName() { return drugName; }
    public String getLotNumber() { return lotNumber; }
    public BigDecimal getReturnedQuantity() { return returnedQuantity; }
    public BigDecimal getBalanceBefore() { return balanceBefore; }
    public BigDecimal getBalanceAfter() { return balanceAfter; }
    public String getLedgerId() { return ledgerId; }
}