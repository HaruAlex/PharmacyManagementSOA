package models.reports.transfer;

import java.time.Instant;
import java.util.List;

/**
 * Payload phan hoi cho API bao cao chuyen kho (BE-103).
 */
public class StockTransferReportResponse {
    private final String reportCode = "STOCK-TRANSFER-REPORT";
    private final Integer branchId;
    private final Instant fromDate;
    private final Instant toDate;
    private final Instant generatedAt;
    private final StockTransferReportSummary summary;
    private final List<StockTransferReportItem> items;

    public StockTransferReportResponse(
            Integer branchId,
            Instant fromDate,
            Instant toDate,
            Instant generatedAt,
            StockTransferReportSummary summary,
            List<StockTransferReportItem> items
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
    public StockTransferReportSummary getSummary() { return summary; }
    public List<StockTransferReportItem> getItems() { return items; }
}