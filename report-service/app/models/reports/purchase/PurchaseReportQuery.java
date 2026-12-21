package models.reports.purchase;

import java.time.Instant;

/**
 * Bộ lọc truy vấn báo cáo nhập hàng (BE-100).
 */
public class PurchaseReportQuery {
    private final Integer branchId;
    private final Long supplierId;
    private final String status;
    private final Instant fromDate;
    private final Instant toDate;

    public PurchaseReportQuery(
            Integer branchId,
            Long supplierId,
            String status,
            Instant fromDate,
            Instant toDate
    ) {
        this.branchId = branchId;
        this.supplierId = supplierId;
        this.status = status;
        this.fromDate = fromDate;
        this.toDate = toDate;
    }

    public Integer getBranchId() { return branchId; }
    public Long getSupplierId() { return supplierId; }
    public String getStatus() { return status; }
    public Instant getFromDate() { return fromDate; }
    public Instant getToDate() { return toDate; }
}
