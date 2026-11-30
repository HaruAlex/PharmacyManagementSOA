package repositories.stocktakes;

import models.stocktakes.Stocktake;
import models.stocktakes.StocktakeItem;

import javax.inject.Singleton;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * Triển khai in-memory cho StocktakeRepository phục vụ phát triển và unit test.
 */
@Singleton
public class InMemoryStocktakeRepository implements StocktakeRepository {

    private final Map<Long, Stocktake> stocktakeStore = new ConcurrentHashMap<>();
    private final AtomicLong stocktakeIdSeq = new AtomicLong(1);
    private final AtomicLong itemIdSeq = new AtomicLong(1);

    // Key: "<branchId>:<lotId>" -> BranchLotSnapshot
    private final Map<String, BranchLotSnapshot> branchStockStore = new ConcurrentHashMap<>();

    public InMemoryStocktakeRepository() {
        // Dữ liệu mẫu khởi tạo sẵn để test nhanh trên local
        seedBranchStock(1L, 101L, 201L, "LOT-PARA-01", 100);
        seedBranchStock(1L, 102L, 202L, "LOT-AMOX-02", 50);
    }

    public void seedBranchStock(Long branchId, Long drugId, Long lotId, String lotNumber, int quantity) {
        branchStockStore.put(key(branchId, lotId), new BranchLotSnapshot(drugId, lotId, lotNumber, quantity));
    }

    @Override
    public Stocktake save(Stocktake stocktake) {
        if (stocktake.getId() == null) {
            stocktake.setId(stocktakeIdSeq.getAndIncrement());
        }
        if (stocktake.getItems() != null) {
            for (StocktakeItem item : stocktake.getItems()) {
                if (item.getId() == null) {
                    item.setId(itemIdSeq.getAndIncrement());
                }
                item.setStocktakeId(stocktake.getId());
            }
        }
        stocktakeStore.put(stocktake.getId(), stocktake);
        return stocktake;
    }

    @Override
    public Optional<Stocktake> findById(Long id) {
        return Optional.ofNullable(stocktakeStore.get(id));
    }

    @Override
    public List<Stocktake> findAll(Long branchId, String status) {
        return stocktakeStore.values().stream()
                .filter(s -> branchId == null || branchId.equals(s.getBranchId()))
                .filter(s -> status == null || status.isBlank() || status.equalsIgnoreCase(s.getStatus()))
                .sorted(Comparator.comparing(Stocktake::getId))
                .collect(Collectors.toList());
    }

    @Override
    public List<BranchLotSnapshot> findBranchLotSnapshots(Long branchId) {
        String prefix = branchId + ":";
        List<BranchLotSnapshot> result = new ArrayList<>();
        for (Map.Entry<String, BranchLotSnapshot> entry : branchStockStore.entrySet()) {
            if (entry.getKey().startsWith(prefix)) {
                result.add(entry.getValue());
            }
        }
        return result;
    }

    @Override
    public Optional<BranchLotSnapshot> findBranchLotSnapshot(Long branchId, Long lotId) {
        return Optional.ofNullable(branchStockStore.get(key(branchId, lotId)));
    }

    @Override
    public int adjustBranchLotStock(Long branchId, Long drugId, Long lotId, int newQuantity) {
        BranchLotSnapshot current = branchStockStore.get(key(branchId, lotId));
        String lotNumber = current != null ? current.lotNumber : ("LOT-" + lotId);
        branchStockStore.put(key(branchId, lotId), new BranchLotSnapshot(drugId, lotId, lotNumber, newQuantity));
        return newQuantity;
    }

    @Override
    public void recordStocktakeLedger(
            Long branchId,
            Long drugId,
            Long lotId,
            Long referenceId,
            int quantityChange,
            int balanceAfter,
            Long userId,
            String note) {
        // Khi nối DB thật / StockLedgerRepository, sẽ ghi bản ghi biến động loại KIEM_KE tại đây.
    }

    private String key(Long branchId, Long lotId) {
        return branchId + ":" + lotId;
    }
}