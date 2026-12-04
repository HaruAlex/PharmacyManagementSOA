package repositories.transferReceive;

import com.google.inject.ImplementedBy;
import models.transferReceive.TransferReceive;

import java.util.List;
import java.util.Optional;

/**
 * Repository riêng cho BE-32: Xác nhận nhận hàng chuyển kho (Transfer Receive).
 * @ImplementedBy giúp Guice tự bind sang InMemoryTransferReceiveRepository mà không cần tạo Guice Module.
 */
@ImplementedBy(InMemoryTransferReceiveRepository.class)
public interface TransferReceiveRepository {

    /**
     * Ảnh chụp dữ liệu của một dòng lô thuốc trong phiếu chuyển kho.
     */
    class TransferLineSnapshot {
        public final Long itemId;          // ID dòng chi tiết phiếu chuyển
        public final Long drugId;          // ID thuốc
        public final Long lotId;           // ID lô thuốc
        public final int quantityShipped;  // Số lượng đã xuất từ kho nguồn

        public TransferLineSnapshot(Long itemId, Long drugId, Long lotId, int quantityShipped) {
            this.itemId = itemId;
            this.drugId = drugId;
            this.lotId = lotId;
            this.quantityShipped = quantityShipped;
        }
    }

    /**
     * Ảnh chụp thông tin phiếu chuyển kho dùng để đối chiếu khi nhận hàng.
     */
    class TransferSnapshot {
        public final Long transferId;                  // ID phiếu chuyển kho
        public final String transferCode;              // Mã phiếu chuyển kho
        public final Long fromBranchId;                // Chi nhánh xuất
        public final Long toBranchId;                  // Chi nhánh nhận
        public String status;                            // Trạng thái phiếu (VD: DANG_CHUYEN, DA_NHAN, NHAN_THIEU)
        public final List<TransferLineSnapshot> items; // Danh sách các dòng lô thuốc đã xuất

        public TransferSnapshot(
                Long transferId,
                String transferCode,
                Long fromBranchId,
                Long toBranchId,
                String status,
                List<TransferLineSnapshot> items) {
            this.transferId = transferId;
            this.transferCode = transferCode;
            this.fromBranchId = fromBranchId;
            this.toBranchId = toBranchId;
            this.status = status;
            this.items = items;
        }
    }

    // Lấy thông tin phiếu chuyển kho theo ID
    Optional<TransferSnapshot> findTransferSnapshotById(Long transferId);

    // Cập nhật trạng thái phiếu chuyển kho sau khi xác nhận nhận hàng
    void updateTransferStatus(Long transferId, String newStatus);

    // Cộng tồn kho theo lô tại chi nhánh nhận và trả về tồn kho mới sau khi cộng
    int addBranchLotStock(Long branchId, Long drugId, Long lotId, int quantityToAdd);

    // Lấy tồn kho hiện tại của lô tại chi nhánh
    int getBranchLotStock(Long branchId, Long lotId);

    // Ghi bản ghi biến động thẻ kho loại CHUYEN_NHAN
    void recordTransferReceiveLedger(
            Long branchId,
            Long drugId,
            Long lotId,
            Long referenceId,
            int quantityChange,
            int balanceAfter,
            Long userId,
            String note);

    // Lưu bản ghi kết quả TransferReceive
    TransferReceive saveReceiveRecord(TransferReceive transferReceive);

    // Kiểm tra xem phiếu chuyển kho đã có bản ghi nhận hàng chưa (chống nhận trùng 2 lần)
    Optional<TransferReceive> findReceiveByTransferId(Long transferId);
}