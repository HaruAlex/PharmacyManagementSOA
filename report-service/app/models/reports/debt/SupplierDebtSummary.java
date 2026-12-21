package models.reports.debt;

import java.math.BigDecimal;

/**
 * Tổng hợp công nợ nhà cung cấp (BE-101).
 */
public class SupplierDebtSummary {
    private final int totalSuppliers;
    private final BigDecimal totalPurchased;
    private final BigDecimal totalPaid;
    private final BigDecimal totalDebt;

    public SupplierDebtSummary(
            int totalSuppliers,
            BigDecimal totalPurchased,
            BigDecimal totalPaid,
            BigDecimal totalDebt
    ) {
        this.totalSuppliers = totalSuppliers;
        this.totalPurchased = totalPurchased;
        this.totalPaid = totalPaid;
        this.totalDebt = totalDebt;
    }

    public int getTotalSuppliers() { return totalSuppliers; }
    public BigDecimal getTotalPurchased() { return totalPurchased; }
    public BigDecimal getTotalPaid() { return totalPaid; }
    public BigDecimal getTotalDebt() { return totalDebt; }
}
