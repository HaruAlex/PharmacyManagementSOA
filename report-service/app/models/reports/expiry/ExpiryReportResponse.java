package models.reports.expiry;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Cau truc du lieu tra ve cho endpoint bao cao thuoc het han / can date (BE-102).
 */
public class ExpiryReportResponse {
    private final String reportCode = "EXPIRY-NEAR-EXPIRY-REPORT";
    private final Integer branchId;
    private final LocalDate asOfDate;
    private final int nearExpiryDays;
    private final Instant generatedAt;
    private final ExpiryReportSummary summary;
    private final List<ExpiryReportItem> items;

    public ExpiryReportResponse(
            Integer branchId,
            LocalDate asOfDate,
            int nearExpiryDays,
            Instant generatedAt,
            ExpiryReportSummary summary,
            List<ExpiryReportItem> items
    ) {
        this.branchId = branchId;
        this.asOfDate = asOfDate;
        this.nearExpiryDays = nearExpiryDays;
        this.generatedAt = generatedAt;
        this.summary = summary;
        this.items = items;
    }

    public String getReportCode() { return reportCode; }
    public Integer getBranchId() { return branchId; }
    public LocalDate getAsOfDate() { return asOfDate; }
    public int getNearExpiryDays() { return nearExpiryDays; }
    public Instant getGeneratedAt() { return generatedAt; }
    public ExpiryReportSummary getSummary() { return summary; }
    public List<ExpiryReportItem> getItems() { return items; }
}