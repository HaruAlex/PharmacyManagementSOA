package models.stocktakes;

import java.util.List;

/**
 * Payload tạo mới phiếu kiểm kê kho.
 * Nếu items để trống/null, service có thể tự chụp snapshot tồn kho hiện tại của chi nhánh.
 */
public class StocktakeCreateRequest {

    private Long branchId;
    private Long createdBy;
    private String note;
    private List<StocktakeItemCountRequest> items;

    public Long getBranchId() {
        return branchId;
    }

    public void setBranchId(Long branchId) {
        this.branchId = branchId;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public List<StocktakeItemCountRequest> getItems() {
        return items;
    }

    public void setItems(List<StocktakeItemCountRequest> items) {
        this.items = items;
    }
}