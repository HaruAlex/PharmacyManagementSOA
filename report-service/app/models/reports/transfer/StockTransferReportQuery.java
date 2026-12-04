package models.reports.transfer;

import java.time.Instant;

/**
 * Tham so truy van bao cao chuyen kho (BE-103).
 * - branchId: loc theo chi nhanh nguon HOAC chi nhanh dich
 * - fromDate / toDate: loc theo thoi diem xuat phieu (shippedAt)
 * - statusFilter: loc theo trang thai phieu (IN_TRANSIT, DISCREPANCY, COMPLETED)
 * - onlyDiscrepancy: true neu chi lay cac phieu co chenh lech
 */
public class StockTransferReportQuery {
    private final Integer branchId;
    private final Long drugId;
    private final String keyword;
    private final Instant fromDate;
    private final Instant toDate;
    private final TransferReportStatus statusFilter;
    private final boolean onlyDiscrepancy;

    public StockTransferReportQuery(
            Integer branchId,
            Long drugId,
            String keyword,
            Instant fromDate,
            Instant toDate,
            TransferReportStatus statusFilter,
            boolean onlyDiscrepancy
    ) {
        this.branchId = branchId;
        this.drugId = drugId;
        this.keyword = keyword;
        this.fromDate = fromDate;
        this.toDate = toDate;
        this.statusFilter = statusFilter;
        this.onlyDiscrepancy = onlyDiscrepancy;
    }

    public Integer getBranchId() { return branchId; }
    public Long getDrugId() { return drugId; }
    public String getKeyword() { return keyword; }
    public Instant getFromDate() { return fromDate; }
    public Instant getToDate() { return toDate; }
    public TransferReportStatus getStatusFilter() { return statusFilter; }
    public boolean isOnlyDiscrepancy() { return onlyDiscrepancy; }
}