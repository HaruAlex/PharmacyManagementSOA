package models.stockTransfers;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Thực thể (Entity) ánh xạ Yêu cầu bổ sung hàng (Stock Transfer Request - BE-70).
 * Lưu thông tin chi nhánh đề nghị bổ sung, kho nguồn cung ứng dự kiến, trạng thái và danh sách thuốc.
 */
public class StockTransferRequestEntity {
    private Long id;
    private String requestCode;                                // Mã yêu cầu bổ sung (VD: TRQ-20261203221500)
    private Integer requestingBranchId;                        // Chi nhánh yêu cầu bổ sung hàng (lấy từ X-Branch-Id)
    private Integer sourceBranchId;                            // Chi nhánh/kho nguồn cung ứng dự kiến (tùy chọn)
    private String status;                                     // Trạng thái yêu cầu: REQUESTED, APPROVED, REJECTED, CANCELLED
    private String note;                                       // Lý do / ghi chú yêu cầu bổ sung
    private Integer createdBy;                                 // ID người tạo yêu cầu
    private LocalDateTime createdAt;                           // Thời điểm tạo yêu cầu
    private List<StockTransferRequestItem> items = new ArrayList<>();

    public StockTransferRequestEntity() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getRequestCode() { return requestCode; }
    public void setRequestCode(String requestCode) { this.requestCode = requestCode; }

    public Integer getRequestingBranchId() { return requestingBranchId; }
    public void setRequestingBranchId(Integer requestingBranchId) { this.requestingBranchId = requestingBranchId; }

    public Integer getSourceBranchId() { return sourceBranchId; }
    public void setSourceBranchId(Integer sourceBranchId) { this.sourceBranchId = sourceBranchId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public Integer getCreatedBy() { return createdBy; }
    public void setCreatedBy(Integer createdBy) { this.createdBy = createdBy; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public List<StockTransferRequestItem> getItems() { return items; }
    public void setItems(List<StockTransferRequestItem> items) { this.items = items; }
}