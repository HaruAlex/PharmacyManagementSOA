package models.stockTransfers;

import java.util.List;

/**
 * Payload đầu vào khi duyệt yêu cầu bổ sung hàng và sinh phiếu chuyển kho (BE-71).
 */
public class ApproveStockTransferRequestPayload {
    // Chi nhánh nguồn xuất hàng (nếu null sẽ ưu tiên lấy từ phiếu yêu cầu gốc)
    public Integer sourceBranchId;

    // Ghi chú duyệt phiếu bổ sung hàng
    public String note;

    // Danh sách dòng duyệt tùy chọn
    public List<ApprovedItemInput> items;

    public static class ApprovedItemInput {
        public Long requestItemId;
        public Integer drugId;
        public Integer lotId;
        public Integer approvedQuantity;
    }
}