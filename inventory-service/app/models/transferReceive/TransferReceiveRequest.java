package models.transferReceive;

import java.util.List;

/**
 * Dữ liệu request body gửi lên khi gọi API xác nhận nhận hàng chuyển kho:
 * POST /api/v1/inventory/transfers/{id}/receive
 */
public class TransferReceiveRequest {
    private String discrepancyReason;               // Lý do thiếu/hỏng hàng (bắt buộc nếu nhận thiếu)
    private String note;                            // Ghi chú thêm (tùy chọn)
    private List<TransferReceiveItemRequest> items; // Danh sách số lượng thực nhận từng lô

    public String getDiscrepancyReason() { return discrepancyReason; }
    public void setDiscrepancyReason(String discrepancyReason) { this.discrepancyReason = discrepancyReason; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public List<TransferReceiveItemRequest> getItems() { return items; }
    public void setItems(List<TransferReceiveItemRequest> items) { this.items = items; }
}