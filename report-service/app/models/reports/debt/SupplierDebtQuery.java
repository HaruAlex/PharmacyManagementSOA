package models.reports.debt;

import java.math.BigDecimal;

/**
 * Bộ lọc truy vấn báo cáo công nợ nhà cung cấp (BE-101).
 */
public class SupplierDebtQuery {
    private final Long supplierId;
    private final String keyword;
    private final BigDecimal minDebt;
    private final boolean onlyWithDebt;

    public SupplierDebtQuery(
            Long supplierId,
            String keyword,
            BigDecimal minDebt,
            boolean onlyWithDebt
    ) {
        this.supplierId = supplierId;
        this.keyword = keyword;
        this.minDebt = minDebt;
        this.onlyWithDebt = onlyWithDebt;
    }

    public Long getSupplierId() { return supplierId; }
    public String getKeyword() { return keyword; }
    public BigDecimal getMinDebt() { return minDebt; }
    public boolean isOnlyWithDebt() { return onlyWithDebt; }
}
