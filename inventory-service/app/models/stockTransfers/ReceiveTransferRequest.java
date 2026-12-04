package models.stockTransfers;

import java.util.ArrayList;
import java.util.List;

/**
 * Payload ghi nhận nhận hàng chuyển kho và chênh lệch (BE-69).
 * Bàn giao: số thực nhận, số thiếu/hỏng và lý do.
 */
public class ReceiveTransferRequest {
    public String note; // Ghi chú tổng quát khi nhận hàng
    public List<ItemDiscrepancy> items = new ArrayList<>();

    public static class ItemDiscrepancy {
        public Long transferItemId;   // ID dòng inventory.StockTransferDetails (tùy chọn)
        public Integer drugId;          // Mã thuốc
        public Integer lotId;           // Mã lô nguồn trên phiếu chuyển kho
        public Integer receivedQuantity; // Số thực nhận (đơn vị cơ sở, >= 0)
        public Integer missingQuantity;  // Số lượng thiếu (>= 0)
        public Integer damagedQuantity;  // Số lượng hỏng (>= 0)
        public String reason;            // Lý do chênh lệch (bắt buộc khi thiếu hoặc hỏng > 0)
    }
}