package models;

import java.math.BigDecimal;

/**
 * SalesReturnDetail Model - Chi tiết trả hàng bán lẻ
 * 
 * Database Table: sales.SalesReturnDetails
 * Mối quan hệ:
 * - FK SalesReturnId → sales.SalesReturns
 * - FK InvoiceDetailId → sales.InvoiceDetails
 * 
 * Mỗi dòng trả hàng liên kết với 1 dòng hóa đơn gốc
 * Có thể trả một phần số lượng
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class SalesReturnDetail {
    
    private Long salesReturnDetailId;  // Primary Key
    private Long salesReturnId;        // FK -> sales.SalesReturns
    private Long invoiceDetailLotId;   // FK -> sales.InvoiceDetailLots
    private BigDecimal quantityBase;   // Số lượng trả theo đơn vị cơ sở
    private BigDecimal refundAmount;   // Tiền hoàn thực tế, không vượt giá trị phần hàng đã bán
    
    // Constructors
    public SalesReturnDetail() {
    }
    
    public SalesReturnDetail(Long salesReturnId, Long invoiceDetailLotId,
                             BigDecimal quantityBase, BigDecimal refundAmount) {
        this.salesReturnId = salesReturnId;
        this.invoiceDetailLotId = invoiceDetailLotId;
        this.quantityBase = quantityBase;
        this.refundAmount = refundAmount;
    }
    
    // Getters & Setters
    public Long getSalesReturnDetailId() { return salesReturnDetailId; }
    public void setSalesReturnDetailId(Long salesReturnDetailId) { this.salesReturnDetailId = salesReturnDetailId; }
    
    public Long getSalesReturnId() { return salesReturnId; }
    public void setSalesReturnId(Long salesReturnId) { this.salesReturnId = salesReturnId; }
    
    public Long getInvoiceDetailLotId() { return invoiceDetailLotId; }
    public void setInvoiceDetailLotId(Long invoiceDetailLotId) { this.invoiceDetailLotId = invoiceDetailLotId; }

    public BigDecimal getQuantityBase() { return quantityBase; }
    public void setQuantityBase(BigDecimal quantityBase) { this.quantityBase = quantityBase; }

    public BigDecimal getRefundAmount() { return refundAmount; }
    public void setRefundAmount(BigDecimal refundAmount) { this.refundAmount = refundAmount; }
    
    @Override
    public String toString() {
        return "SalesReturnDetail{" +
                "salesReturnDetailId=" + salesReturnDetailId +
                ", salesReturnId=" + salesReturnId +
                ", invoiceDetailLotId=" + invoiceDetailLotId +
                ", quantityBase=" + quantityBase +
                ", refundAmount=" + refundAmount +
                '}';
    }
}
