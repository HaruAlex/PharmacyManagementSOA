package models.stocktakes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Entity đại diện cho một phiếu kiểm kê kho tại chi nhánh.
 */
public class Stocktake {

    // Trạng thái vòng đời phiếu kiểm kê
    public static final String STATUS_IN_PROGRESS = "DANG_KIEM_KE";
    public static final String STATUS_COMPLETED   = "DA_HOAN_TAT";
    public static final String STATUS_CANCELLED   = "DA_HUY";

    private Long id;
    private String stocktakeCode;          // Mã phiếu kiểm kê (VD: KK-20261129-001)
    private Long branchId;                 // ID chi nhánh/kho được kiểm kê
    private String status;                 // Trạng thái phiếu kiểm kê
    private String note;                   // Ghi chú kiểm kê
    private Long createdBy;                // ID người tạo phiếu
    private Long completedBy;              // ID người hoàn tất/chốt kiểm kê
    private Instant createdAt;             // Thời điểm tạo phiếu
    private Instant completedAt;           // Thời điểm hoàn tất kiểm kê
    private List<StocktakeItem> items = new ArrayList<>(); // Danh sách dòng lô thuốc kiểm kê

    public Stocktake() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
    }

    public Long getCompletedBy() {
        return completedBy;
    }

    public void setCompletedBy(Long completedBy) {
        this.completedBy = completedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public List<StocktakeItem> getItems() {
        return items;
    }

    public void setItems(List<StocktakeItem> items) {
        this.items = items;
    }
}