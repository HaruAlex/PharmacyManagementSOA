package models.reports.inventory;

/**
 * Tổng hợp số lượng Tồn đầu kỳ, Nhập, Xuất, Tồn cuối kỳ toàn báo cáo.
 */
public class InventoryReportSummary {
    private final int totalItems;
    private final long totalOpeningStock;
    private final long totalInboundStock;
    private final long totalOutboundStock;
    private final long totalClosingStock;

    public InventoryReportSummary(
            int totalItems,
            long totalOpeningStock,
            long totalInboundStock,
            long totalOutboundStock,
            long totalClosingStock
    ) {
        this.totalItems = totalItems;
        this.totalOpeningStock = totalOpeningStock;
        this.totalInboundStock = totalInboundStock;
        this.totalOutboundStock = totalOutboundStock;
        this.totalClosingStock = totalClosingStock;
    }

    public int getTotalItems() { return totalItems; }
    public long getTotalOpeningStock() { return totalOpeningStock; }
    public long getTotalInboundStock() { return totalInboundStock; }
    public long getTotalOutboundStock() { return totalOutboundStock; }
    public long getTotalClosingStock() { return totalClosingStock; }
}