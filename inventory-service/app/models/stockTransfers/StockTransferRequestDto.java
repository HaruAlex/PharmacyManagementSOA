package models.stockTransfers;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO bàn giao cho API Yêu cầu bổ sung hàng (Stock Transfer Requests - BE-70).
 */
public class StockTransferRequestDto {
    public Long id;
    public String requestCode;
    public Integer requestingBranchId;
    public Integer sourceBranchId;
    public String status;
    public String note;
    public Integer createdBy;
    public LocalDateTime createdAt;
    public List<StockTransferRequestItem> items = new ArrayList<>();

    public StockTransferRequestDto() {}
}