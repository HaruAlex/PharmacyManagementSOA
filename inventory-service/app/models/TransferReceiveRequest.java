package models;

import java.util.List;

/**
 * DTO request body cho API xác nhận nhận hàng chuyển kho:
 * POST /api/v1/inventory/transfers/{id}/receive
 */
public class TransferReceiveRequest {
    private String discrepancyReason;               // Lý do chênh lệch (bắt buộc nếu nhận thiếu so với số xuất)
    private String note;                            // Ghi chú bổ sung (tùy chọn)
    private List<TransferReceiveItemRequest> items; // Danh sách số lượng thực nhận từng lô

    public TransferReceiveRequest() {}

    public String getDiscrepancyReason() { return discrepancyReason; }
    public void setDiscrepancyReason(String discrepancyReason) { this.discrepancyReason = discrepancyReason; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public List<TransferReceiveItemRequest> getItems() { return items; }
    public void setItems(List<TransferReceiveItemRequest> items) { this.items = items; }
}