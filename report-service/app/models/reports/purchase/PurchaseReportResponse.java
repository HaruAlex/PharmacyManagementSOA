package models.reports.purchase;

import java.time.Instant;
import java.util.List;

/**
 * Dữ liệu trả về cho API báo cáo nhập hàng (BE-100).
 */
public class PurchaseReportResponse {
    private final String reportCode = "PURCHASE-REPORT";
    private final Integer branchId;
    private final Instant fromDate;
    private final Instant toDate;
    private final Instant generatedAt;
    private final PurchaseReportSummary summary;
    private final List<PurchaseReportItem> items;

    public PurchaseReportResponse(
            Integer branchId,
            Instant fromDate,
            Instant toDate,
            Instant generatedAt,
            PurchaseReportSummary summary,
            List<PurchaseReportItem> items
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
    public PurchaseReportSummary getSummary() { return summary; }
    public List<PurchaseReportItem> getItems() { return items; }
}
