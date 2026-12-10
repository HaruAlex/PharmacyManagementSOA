package models.stockTransfers;

import java.util.ArrayList;
import java.util.List;

/**
 * Kết quả bàn giao sau khi ghi nhận chênh lệch khi nhận hàng chuyển kho (BE-69).
 */
public class ReceiveTransferResponse {
    public Long transferId;
    public String transferCode;
    public Integer sourceBranchId;
    public Integer targetBranchId;
    public String status;
    public boolean hasDiscrepancy;
    public String note;
    public List<ReceivedItemSummary> items = new ArrayList<>();

    public static class ReceivedItemSummary {
        public Long transferItemId;
        public Integer drugId;
        public Integer lotId;
        public String lotNumber;
        public Integer transferredQuantity; // Số lượng trên phiếu chuyển
        public Integer receivedQuantity;    // Số thực nhận
        public Integer missingQuantity;     // Số lượng thiếu
        public Integer damagedQuantity;     // Số lượng hỏng
        public Long targetLotId;
        public String reason;               // Lý do chênh lệch
        public Integer targetBalanceAfter;  // Tồn lô tại chi nhánh nhận sau xử lý
    }
}