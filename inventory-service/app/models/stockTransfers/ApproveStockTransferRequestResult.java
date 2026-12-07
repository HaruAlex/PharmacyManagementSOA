package models.stockTransfers;

/**
 * Kết quả trả về sau khi duyệt yêu cầu bổ sung hàng và sinh phiếu chuyển kho (BE-71).
 */
public class ApproveStockTransferRequestResult {
    // Thông tin yêu cầu bổ sung hàng sau khi chuyển trạng thái APPROVED
    public StockTransferRequestDto request;

    // Mã phiếu chuyển kho mới được sinh ra (ví dụ STF-...)
    public String generatedTransferCode;

    // ID phiếu chuyển kho mới được sinh ra
    public Long generatedTransferId;
}