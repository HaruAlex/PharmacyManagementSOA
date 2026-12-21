package models.reports.debt;

import java.math.BigDecimal;

/**
 * Chi tiết công nợ từng nhà cung cấp (BE-101).
 */
public class SupplierDebtItem {
    private final Long supplierId;
    private final String supplierCode;
    private final String supplierName;
    private final String contactPerson;
    private final String phone;
    private final BigDecimal totalPurchased;
    private final BigDecimal totalPaid;
    private final BigDecimal currentDebt;
    private final int pendingOrdersCount;

    public SupplierDebtItem(
            Long supplierId,
            String supplierCode,
            String supplierName,
            String contactPerson,
            String phone,
            BigDecimal totalPurchased,
            BigDecimal totalPaid,
            BigDecimal currentDebt,
            int pendingOrdersCount
    ) {
        this.supplierId = supplierId;
        this.supplierCode = supplierCode;
        this.supplierName = supplierName;
        this.contactPerson = contactPerson;
        this.phone = phone;
        this.totalPurchased = totalPurchased;
        this.totalPaid = totalPaid;
        this.currentDebt = currentDebt;
        this.pendingOrdersCount = pendingOrdersCount;
    }

    public Long getSupplierId() { return supplierId; }
    public String getSupplierCode() { return supplierCode; }
    public String getSupplierName() { return supplierName; }
    public String getContactPerson() { return contactPerson; }
    public String getPhone() { return phone; }
    public BigDecimal getTotalPurchased() { return totalPurchased; }
    public BigDecimal getTotalPaid() { return totalPaid; }
    public BigDecimal getCurrentDebt() { return currentDebt; }
    public int getPendingOrdersCount() { return pendingOrdersCount; }
}
