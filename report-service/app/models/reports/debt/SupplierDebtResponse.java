package models.reports.debt;

import java.time.Instant;
import java.util.List;

/**
 * Dữ liệu trả về cho API báo cáo công nợ nhà cung cấp (BE-101).
 */
public class SupplierDebtResponse {
    private final String reportCode = "SUPPLIER-DEBT-REPORT";
    private final Instant asOfDate;
    private final Instant generatedAt;
    private final SupplierDebtSummary summary;
    private final List<SupplierDebtItem> items;

    public SupplierDebtResponse(
            Instant asOfDate,
            Instant generatedAt,
            SupplierDebtSummary summary,
            List<SupplierDebtItem> items
    ) {
        this.asOfDate = asOfDate;
        this.generatedAt = generatedAt;
        this.summary = summary;
        this.items = items;
    }

    public String getReportCode() { return reportCode; }
    public Instant getAsOfDate() { return asOfDate; }
    public Instant getGeneratedAt() { return generatedAt; }
    public SupplierDebtSummary getSummary() { return summary; }
    public List<SupplierDebtItem> getItems() { return items; }
}
