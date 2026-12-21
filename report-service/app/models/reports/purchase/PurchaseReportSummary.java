package models.reports.purchase;

import java.math.BigDecimal;

/**
 * Tổng hợp báo cáo nhập hàng (BE-100).
 */
public class PurchaseReportSummary {
    private final int totalOrders;
    private final BigDecimal totalAmount;
    private final BigDecimal totalPaid;
    private final BigDecimal totalDebt;

    public PurchaseReportSummary(
            int totalOrders,
            BigDecimal totalAmount,
            BigDecimal totalPaid,
            BigDecimal totalDebt
    ) {
        this.totalOrders = totalOrders;
        this.totalAmount = totalAmount;
        this.totalPaid = totalPaid;
        this.totalDebt = totalDebt;
    }

    public int getTotalOrders() { return totalOrders; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public BigDecimal getTotalPaid() { return totalPaid; }
    public BigDecimal getTotalDebt() { return totalDebt; }
}
