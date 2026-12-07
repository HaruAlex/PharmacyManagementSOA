package models.reports.inventory;

import java.time.Instant;

/**
 * Bộ lọc truy vấn báo cáo tồn kho trong khoảng [fromDate, toDate].
 */
public class InventoryReportQuery {
    private final Integer branchId;
    private final Long drugId;
    private final String keyword;
    private final Instant fromDate;
    private final Instant toDate;
    private final boolean groupByLot;

    public InventoryReportQuery(
            Integer branchId,
            Long drugId,
            String keyword,
            Instant fromDate,
            Instant toDate,
            boolean groupByLot
    ) {
        this.branchId = branchId;
        this.drugId = drugId;
        this.keyword = keyword;
        this.fromDate = fromDate;
        this.toDate = toDate;
        this.groupByLot = groupByLot;
    }

    public Integer getBranchId() { return branchId; }
    public Long getDrugId() { return drugId; }
    public String getKeyword() { return keyword; }
    public Instant getFromDate() { return fromDate; }
    public Instant getToDate() { return toDate; }
    public boolean isGroupByLot() { return groupByLot; }
}