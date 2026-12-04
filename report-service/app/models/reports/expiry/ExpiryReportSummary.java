package models.reports.expiry;

import java.math.BigDecimal;

/**
 * Khoi tong hop ket qua ban giao BE-102:
 * thong ke so lo, so luong ton va gia tri ton that theo tung nhom va tong cong.
 */
public class ExpiryReportSummary {
    private final int totalItems;
    private final int expiredCount;
    private final int nearExpiryCount;
    private final long totalQuantity;
    private final BigDecimal expiredLossAmount;
    private final BigDecimal nearExpiryLossAmount;
    private final BigDecimal totalLossAmount;

    public ExpiryReportSummary(
            int totalItems,
            int expiredCount,
            int nearExpiryCount,
            long totalQuantity,
            BigDecimal expiredLossAmount,
            BigDecimal nearExpiryLossAmount,
            BigDecimal totalLossAmount
    ) {
        this.totalItems = totalItems;
        this.expiredCount = expiredCount;
        this.nearExpiryCount = nearExpiryCount;
        this.totalQuantity = totalQuantity;
        this.expiredLossAmount = expiredLossAmount;
        this.nearExpiryLossAmount = nearExpiryLossAmount;
        this.totalLossAmount = totalLossAmount;
    }

    public int getTotalItems() { return totalItems; }
    public int getExpiredCount() { return expiredCount; }
    public int getNearExpiryCount() { return nearExpiryCount; }
    public long getTotalQuantity() { return totalQuantity; }
    public BigDecimal getExpiredLossAmount() { return expiredLossAmount; }
    public BigDecimal getNearExpiryLossAmount() { return nearExpiryLossAmount; }
    public BigDecimal getTotalLossAmount() { return totalLossAmount; }
}