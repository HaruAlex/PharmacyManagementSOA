package models.reports.transfer;

import java.math.BigDecimal;

/**
 * Khoi tong hop ket qua ban giao BE-103:
 * tong so phieu, so phieu dang chuyen / chenh lech / hoan tat,
 * tong hang dang chuyen va tong chenh lech (so luong & gia tri).
 */
public class StockTransferReportSummary {
    private final int totalTransfers;
    private final int inTransitCount;
    private final int discrepancyCount;
    private final int completedCount;
    private final long totalShippedQuantity;
    private final long totalReceivedQuantity;
    private final long totalInTransitQuantity;
    private final long totalDiscrepancyQuantity;
    private final BigDecimal totalDiscrepancyValue;

    public StockTransferReportSummary(
            int totalTransfers,
            int inTransitCount,
            int discrepancyCount,
            int completedCount,
            long totalShippedQuantity,
            long totalReceivedQuantity,
            long totalInTransitQuantity,
            long totalDiscrepancyQuantity,
            BigDecimal totalDiscrepancyValue
    ) {
        this.totalTransfers = totalTransfers;
        this.inTransitCount = inTransitCount;
        this.discrepancyCount = discrepancyCount;
        this.completedCount = completedCount;
        this.totalShippedQuantity = totalShippedQuantity;
        this.totalReceivedQuantity = totalReceivedQuantity;
        this.totalInTransitQuantity = totalInTransitQuantity;
        this.totalDiscrepancyQuantity = totalDiscrepancyQuantity;
        this.totalDiscrepancyValue = totalDiscrepancyValue;
    }

    public int getTotalTransfers() { return totalTransfers; }
    public int getInTransitCount() { return inTransitCount; }
    public int getDiscrepancyCount() { return discrepancyCount; }
    public int getCompletedCount() { return completedCount; }
    public long getTotalShippedQuantity() { return totalShippedQuantity; }
    public long getTotalReceivedQuantity() { return totalReceivedQuantity; }
    public long getTotalInTransitQuantity() { return totalInTransitQuantity; }
    public long getTotalDiscrepancyQuantity() { return totalDiscrepancyQuantity; }
    public BigDecimal getTotalDiscrepancyValue() { return totalDiscrepancyValue; }
}