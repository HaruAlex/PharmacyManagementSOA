package models.stocktakes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * [BE-72] Kết quả so sánh tồn sổ sách (systemQuantity) và tồn thực tế (actualQuantity)
 * khi hoàn thiện phiếu kiểm kê.
 */
public class StocktakeComparisonResponse {

    private Long stocktakeId;
    private String stocktakeCode;
    private Long branchId;
    private String status;
    private Long completedBy;
    private Instant completedAt;

    private int totalItems;          // Tổng số dòng kiểm kê đối chiếu
    private int matchedItems;        // Số dòng khớp tồn (chênh lệch = 0)
    private int discrepantItems;     // Số dòng lệch tồn (chênh lệch != 0)
    private int totalSystemQuantity; // Tổng tồn trên hệ thống (systemQuantity)
    private int totalActualQuantity; // Tổng tồn thực tế (actualQuantity)
    private int totalDiscrepancy;    // Tổng chênh lệch = totalActualQuantity - totalSystemQuantity

    private List<StocktakeComparisonItem> items = new ArrayList<>();

    public Long getStocktakeId() {
        return stocktakeId;
    }

    public void setStocktakeId(Long stocktakeId) {
        this.stocktakeId = stocktakeId;
    }

    public String getStocktakeCode() {
        return stocktakeCode;
    }

    public void setStocktakeCode(String stocktakeCode) {
        this.stocktakeCode = stocktakeCode;
    }

    public Long getBranchId() {
        return branchId;
    }

    public void setBranchId(Long branchId) {
        this.branchId = branchId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Long getCompletedBy() {
        return completedBy;
    }

    public void setCompletedBy(Long completedBy) {
        this.completedBy = completedBy;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public int getTotalItems() {
        return totalItems;
    }

    public void setTotalItems(int totalItems) {
        this.totalItems = totalItems;
    }

    public int getMatchedItems() {
        return matchedItems;
    }

    public void setMatchedItems(int matchedItems) {
        this.matchedItems = matchedItems;
    }

    public int getDiscrepantItems() {
        return discrepantItems;
    }

    public void setDiscrepantItems(int discrepantItems) {
        this.discrepantItems = discrepantItems;
    }

    public int getTotalSystemQuantity() {
        return totalSystemQuantity;
    }

    public void setTotalSystemQuantity(int totalSystemQuantity) {
        this.totalSystemQuantity = totalSystemQuantity;
    }

    public int getTotalActualQuantity() {
        return totalActualQuantity;
    }

    public void setTotalActualQuantity(int totalActualQuantity) {
        this.totalActualQuantity = totalActualQuantity;
    }

    public int getTotalDiscrepancy() {
        return totalDiscrepancy;
    }

    public void setTotalDiscrepancy(int totalDiscrepancy) {
        this.totalDiscrepancy = totalDiscrepancy;
    }

    public List<StocktakeComparisonItem> getItems() {
        return items;
    }

    public void setItems(List<StocktakeComparisonItem> items) {
        this.items = items;
    }

    /**
     * Chi tiết so sánh systemQuantity / actualQuantity cho từng dòng lô thuốc.
     */
    public static class StocktakeComparisonItem {

        private Long itemId;
        private Long drugId;
        private Long lotId;
        private String lotNumber;
        private int systemQuantity;      // Tồn hệ thống
        private int actualQuantity;      // Tồn thực tế (lấy từ countedQuantity)
        private int discrepancy;         // Chênh lệch = actualQuantity - systemQuantity
        private String comparisonStatus; // KHOP | THIEU | THUA
        private String reason;

        public Long getItemId() {
            return itemId;
        }

        public void setItemId(Long itemId) {
            this.itemId = itemId;
        }

        public Long getDrugId() {
            return drugId;
        }

        public void setDrugId(Long drugId) {
            this.drugId = drugId;
        }

        public Long getLotId() {
            return lotId;
        }

        public void setLotId(Long lotId) {
            this.lotId = lotId;
        }

        public String getLotNumber() {
            return lotNumber;
        }

        public void setLotNumber(String lotNumber) {
            this.lotNumber = lotNumber;
        }

        public int getSystemQuantity() {
            return systemQuantity;
        }

        public void setSystemQuantity(int systemQuantity) {
            this.systemQuantity = systemQuantity;
        }

        public int getActualQuantity() {
            return actualQuantity;
        }

        public void setActualQuantity(int actualQuantity) {
            this.actualQuantity = actualQuantity;
        }

        public int getDiscrepancy() {
            return discrepancy;
        }

        public void setDiscrepancy(int discrepancy) {
            this.discrepancy = discrepancy;
        }

        public String getComparisonStatus() {
            return comparisonStatus;
        }

        public void setComparisonStatus(String comparisonStatus) {
            this.comparisonStatus = comparisonStatus;
        }

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }
    }
}