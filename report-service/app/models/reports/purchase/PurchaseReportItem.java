package models.reports.purchase;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Chi tiết từng phiếu nhập hàng trong báo cáo (BE-100).
 */
public class PurchaseReportItem {
    private final Long purchaseOrderId;
    private final String purchaseOrderCode;
    private final Instant orderDate;
    private final Long supplierId;
    private final String supplierName;
    private final Integer branchId;
    private final String branchName;
    private final String status;
    private final BigDecimal totalAmount;
    private final BigDecimal paidAmount;
    private final BigDecimal debtAmount;
    private final int itemCount;
    private final Instant createdAt;

    public PurchaseReportItem(
            Long purchaseOrderId,
            String purchaseOrderCode,
            Instant orderDate,
            Long supplierId,
            String supplierName,
            Integer branchId,
            String branchName,
            String status,
            BigDecimal totalAmount,
            BigDecimal paidAmount,
            BigDecimal debtAmount,
            int itemCount,
            Instant createdAt
    ) {
        this.purchaseOrderId = purchaseOrderId;
        this.purchaseOrderCode = purchaseOrderCode;
        this.orderDate = orderDate;
        this.supplierId = supplierId;
        this.supplierName = supplierName;
        this.branchId = branchId;
        this.branchName = branchName;
        this.status = status;
        this.totalAmount = totalAmount;
        this.paidAmount = paidAmount;
        this.debtAmount = debtAmount;
        this.itemCount = itemCount;
        this.createdAt = createdAt;
    }

    public Long getPurchaseOrderId() { return purchaseOrderId; }
    public String getPurchaseOrderCode() { return purchaseOrderCode; }
    public Instant getOrderDate() { return orderDate; }
    public Long getSupplierId() { return supplierId; }
    public String getSupplierName() { return supplierName; }
    public Integer getBranchId() { return branchId; }
    public String getBranchName() { return branchName; }
    public String getStatus() { return status; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public BigDecimal getDebtAmount() { return debtAmount; }
    public int getItemCount() { return itemCount; }
    public Instant getCreatedAt() { return createdAt; }
}
