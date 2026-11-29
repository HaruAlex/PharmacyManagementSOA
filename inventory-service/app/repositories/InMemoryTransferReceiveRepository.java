package repositories;

import models.StockTransfer;
import models.StockTransferItem;
import models.TransferReceive;

import javax.inject.Singleton;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Cài đặt In-Memory cho TransferReceiveRepository giúp chạy API ngay khi chưa có SQL Server.
 */
@Singleton
public class InMemoryTransferReceiveRepository implements TransferReceiveRepository {

    private final Map<Long, StockTransfer> transferStore = new ConcurrentHashMap<>();
    private final Map<Long, TransferReceive> receiveStoreByTransferId = new ConcurrentHashMap<>();
    private final AtomicLong idGenerator = new AtomicLong(1);

    public InMemoryTransferReceiveRepository() {
        seedSampleTransfer();
    }

    // Dữ liệu mẫu: Phiếu chuyển kho ID = 1 từ Kho tổng (Branch 1) sang Chi nhánh 2 (Branch 2)
    private void seedSampleTransfer() {
        StockTransferItem item1 = new StockTransferItem();
        item1.setId(101L);
        item1.setTransferId(1L);
        item1.setDrugId(10L);
        item1.setLotId(1001L);
        item1.setQuantityShipped(100);

        StockTransferItem item2 = new StockTransferItem();
        item2.setId(102L);
        item2.setTransferId(1L);
        item2.setDrugId(11L);
        item2.setLotId(1002L);
        item2.setQuantityShipped(40);

        StockTransfer transfer = new StockTransfer();
        transfer.setId(1L);
        transfer.setCode("CK-20261129-001");
        transfer.setFromBranchId(1L);
        transfer.setToBranchId(2L);
        transfer.setStatus("DANG_CHUYEN");
        transfer.setItems(Arrays.asList(item1, item2));

        transferStore.put(transfer.getId(), transfer);
    }

    @Override
    public Optional<StockTransfer> findTransferById(Long transferId) {
        return Optional.ofNullable(transferStore.get(transferId));
    }

    @Override
    public void updateTransferStatus(Long transferId, String newStatus) {
        StockTransfer transfer = transferStore.get(transferId);
        if (transfer != null) {
            transfer.setStatus(newStatus);
        }
    }

    @Override
    public TransferReceive saveReceiveRecord(TransferReceive transferReceive) {
        if (transferReceive.getId() == null) {
            transferReceive.setId(idGenerator.getAndIncrement());
        }
        receiveStoreByTransferId.put(transferReceive.getTransferId(), transferReceive);
        return transferReceive;
    }

    @Override
    public Optional<TransferReceive> findReceiveByTransferId(Long transferId) {
        return Optional.ofNullable(receiveStoreByTransferId.get(transferId));
    }
}