package repositories;

import models.StockTransfer;
import models.TransferReceive;
import java.util.Optional;

/**
 * Giao diện truy xuất dữ liệu phục vụ nghiệp vụ nhận hàng chuyển kho (BE-32).
 */
public interface TransferReceiveRepository {
    // Tìm phiếu chuyển kho theo ID để kiểm tra trạng thái và danh sách lô xuất
    Optional<StockTransfer> findTransferById(Long transferId);

    // Cập nhật trạng thái phiếu chuyển kho sau khi nhận (DA_NHAN hoặc NHAN_THIEU)
    void updateTransferStatus(Long transferId, String newStatus);

    // Lưu kết quả TransferReceive (dùng để chống nhận trùng lặp 2 lần)
    TransferReceive saveReceiveRecord(TransferReceive transferReceive);

    // Tìm bản ghi TransferReceive theo transferId (nếu phiếu đã nhận trước đó)
    Optional<TransferReceive> findReceiveByTransferId(Long transferId);
}