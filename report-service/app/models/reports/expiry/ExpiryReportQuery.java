package models.reports.expiry;

import java.time.LocalDate;

/**
 * Tham so loc cho bao cao thuoc het han, can date (BE-102).
 * - asOfDate: ngay moc tinh han (mac dinh hom nay neu null)
 * - nearExpiryDays: so ngay canh bao can date (mac dinh 30 ngay neu null)
 * - statusFilter: loc theo EXPIRED, NEAR_EXPIRY hoac null (lay ca hai)
 */
public class ExpiryReportQuery {
    private final Integer branchId;
    private final Long drugId;
    private final String keyword;
    private final LocalDate asOfDate;
    private final Integer nearExpiryDays;
    private final ExpiryStatus statusFilter;

    public ExpiryReportQuery(
            Integer branchId,
            Long drugId,
            String keyword,
            LocalDate asOfDate,
            Integer nearExpiryDays,
            ExpiryStatus statusFilter
    ) {
        this.branchId = branchId;
        this.drugId = drugId;
        this.keyword = keyword;
        this.asOfDate = asOfDate;
        this.nearExpiryDays = nearExpiryDays;
        this.statusFilter = statusFilter;
    }

    public Integer getBranchId() { return branchId; }
    public Long getDrugId() { return drugId; }
    public String getKeyword() { return keyword; }
    public LocalDate getAsOfDate() { return asOfDate; }
    public Integer getNearExpiryDays() { return nearExpiryDays; }
    public ExpiryStatus getStatusFilter() { return statusFilter; }
}