package repositories.transferReceive;

import models.transferReceive.TransferReceive;

import javax.inject.Singleton;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Cài đặt lưu trữ tạm trong bộ nhớ (In-Memory) cho TransferReceiveRepository,
 * cho phép chạy và test API ngay khi chưa dựng xong database SQL Server.
 */
@Singleton
public class InMemoryTransferReceiveRepository implements TransferReceiveRepository {

    // Lưu danh sách phiếu chuyển kho mẫu theo transferId
    private final Map<Long, TransferSnapshot> transferStore = new ConcurrentHashMap<>();
    // Lưu kết quả nhận hàng theo transferId để kiểm soát nhận trùng lặp
    private final Map<Long, TransferReceive> receiveStore = new ConcurrentHashMap<>();
    // Lưu tồn kho theo khóa "<branchId>_<lotId>"
    private final Map<String, Integer> branchLotStockStore = new ConcurrentHashMap<>();
    // Bộ sinh ID tự tăng cho bản ghi TransferReceive
    private final AtomicLong idSeq = new AtomicLong(1);

    public InMemoryTransferReceiveRepository() {
        // Seed dữ liệu mẫu: phiếu chuyển ID = 1 từ Chi nhánh 1 -> Chi nhánh 2, đang ở trạng thái DANG_CHUYEN
        TransferLineSnapshot line1 = new TransferLineSnapshot(101L, 10L, 1001L, 100);
        TransferLineSnapshot line2 = new TransferLineSnapshot(102L, 11L, 1002L, 40);

        TransferSnapshot transfer = new TransferSnapshot(
                1L,
                "CK-20261129-001",
                1L,
                2L,
                "DANG_CHUYEN",
                Arrays.asList(line1, line2)
        );
        transferStore.put(transfer.transferId, transfer);

        // Giả lập chi nhánh 2 đang có sẵn 20 đơn vị của lô 1001; lô 1002 chưa có tồn (mặc định 0)
        branchLotStockStore.put("2_1001", 20);
    }

    // Ghép branchId và lotId thành khóa duy nhất trong Map tồn kho
    private String stockKey(Long branchId, Long lotId) {
        return branchId + "_" + lotId;
    }

    @Override
    public Optional<TransferSnapshot> findTransferSnapshotById(Long transferId) {
        return Optional.ofNullable(transferStore.get(transferId));
    }

    @Override
    public void updateTransferStatus(Long transferId, String newStatus) {
        TransferSnapshot transfer = transferStore.get(transferId);
        if (transfer != null) {
            transfer.status = newStatus;
        }
    }

    @Override
    public int addBranchLotStock(Long branchId, Long drugId, Long lotId, int quantityToAdd) {
        // merge sẽ tạo mới nếu chưa có key hoặc cộng dồn nếu đã tồn tại
        return branchLotStockStore.merge(stockKey(branchId, lotId), quantityToAdd, Integer::sum);
    }

    @Override
    public int getBranchLotStock(Long branchId, Long lotId) {
        return branchLotStockStore.getOrDefault(stockKey(branchId, lotId), 0);
    }

    @Override
    public void recordTransferReceiveLedger(
            Long branchId,
            Long drugId,
            Long lotId,
            Long referenceId,
            int quantityChange,
            int balanceAfter,
            Long userId,
            String note) {
        // Khi tích hợp SQL Server thật, hàm này sẽ INSERT bản ghi thẻ kho loại CHUYEN_NHAN
    }

    @Override
    public TransferReceive saveReceiveRecord(TransferReceive transferReceive) {
        if (transferReceive.getId() == null) {
            transferReceive.setId(idSeq.getAndIncrement());
        }
        receiveStore.put(transferReceive.getTransferId(), transferReceive);
        return transferReceive;
    }

    @Override
    public Optional<TransferReceive> findReceiveByTransferId(Long transferId) {
        return Optional.ofNullable(receiveStore.get(transferId));
    }
}