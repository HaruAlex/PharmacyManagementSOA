package models.stockTransfers;

import java.util.ArrayList;
import java.util.List;

/**
 * Payload JSON đầu vào khi tạo mới Yêu cầu bổ sung hàng (POST /api/v1/inventory/transfer-requests).
 */
public class CreateStockTransferRequestPayload {
    public Integer sourceBranchId;  // Kho/chi nhánh nguồn dự kiến cấp hàng (tùy chọn, nếu có phải khác chi nhánh yêu cầu)
    public String note;             // Ghi chú / lý do bổ sung hàng
    public Integer createdBy;       // ID người tạo (nếu không truyền qua header X-User-Id)
    public List<StockTransferRequestItem> items = new ArrayList<>();
}