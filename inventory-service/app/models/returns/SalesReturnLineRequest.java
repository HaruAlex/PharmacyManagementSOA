package models.returns;

import java.math.BigDecimal;

public class SalesReturnLineRequest {
    private Long invoiceDetailLotId;
    private BigDecimal quantityBase;

    public Long getInvoiceDetailLotId() { return invoiceDetailLotId; }
    public void setInvoiceDetailLotId(Long invoiceDetailLotId) { this.invoiceDetailLotId = invoiceDetailLotId; }
    public BigDecimal getQuantityBase() { return quantityBase; }
    public void setQuantityBase(BigDecimal quantityBase) { this.quantityBase = quantityBase; }
}
