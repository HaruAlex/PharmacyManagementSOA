package models.reports.inventory;

import java.time.Instant;
import java.util.List;

/**
 * Dữ liệu trả về cho API báo cáo tồn kho theo kỳ (BE-99).
 */
public class InventoryReportResponse {
    private final String reportCode = "INV-PERIOD-REPORT";
    private final Integer branchId;
    private final Instant fromDate;
    private final Instant toDate;
    private final Instant generatedAt;
    private final InventoryReportSummary summary;
    private final List<InventoryReportItem> items;

    public InventoryReportResponse(
            Integer branchId,
            Instant fromDate,
            Instant toDate,
            Instant generatedAt,
            InventoryReportSummary summary,
            List<InventoryReportItem> items
    ) {
        this.branchId = branchId;
        this.fromDate = fromDate;
        this.toDate = toDate;
        this.generatedAt = generatedAt;
        this.summary = summary;
        this.items = items;
    }

    public String getReportCode() { return reportCode; }
    public Integer getBranchId() { return branchId; }
    public Instant getFromDate() { return fromDate; }
    public Instant getToDate() { return toDate; }
    public Instant getGeneratedAt() { return generatedAt; }
    public InventoryReportSummary getSummary() { return summary; }
    public List<InventoryReportItem> getItems() { return items; }
}