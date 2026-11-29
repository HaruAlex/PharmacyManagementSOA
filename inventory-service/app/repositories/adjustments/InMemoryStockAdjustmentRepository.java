package repositories.adjustments;

import models.adjustments.StockAdjustment;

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
 * Triển khai Repository in-memory cho BE-34 khi chưa kết nối DB thật.
 * Tự động seed dữ liệu mẫu để test API và unit test chạy độc lập.
 */
@Singleton
public class InMemoryStockAdjustmentRepository implements StockAdjustmentRepository {

    public static class LedgerEntry {
        public final Long adjustmentId;
        public final Long branchId;
        public final Long drugId;
        public final Long lotId;
        public final int deltaQuantity;
        public final String reason;

        public LedgerEntry(Long adjustmentId, Long branchId, Long drugId, Long lotId, int deltaQuantity, String reason) {
            this.adjustmentId = adjustmentId;
            this.branchId = branchId;
            this.drugId = drugId;
            this.lotId = lotId;
            this.deltaQuantity = deltaQuantity;
            this.reason = reason;
        }
    }

    private final Map<Long, StockAdjustment> adjustments = new ConcurrentHashMap<>();
    private final Map<String, BranchLotStock> branchLotStocks = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> sequences = new ConcurrentHashMap<>();
    private final List<LedgerEntry> ledgerEntries = new ArrayList<>();
    private final AtomicLong idGenerator = new AtomicLong(1);
    private final AtomicLong itemIdGenerator = new AtomicLong(1);

    public InMemoryStockAdjustmentRepository() {
        // Seed dữ liệu mẫu khi chưa có DB thật để test nhanh mọi luồng
        seedBranchStock(1L, 101L, 201L, "LOT-PARACETAMOL-01", 120);
        seedBranchStock(1L, 102L, 202L, "LOT-AMOXICILLIN-02", 80);
        seedBranchStock(2L, 101L, 203L, "LOT-PARACETAMOL-03", 50);
    }

    public void seedBranchStock(Long branchId, Long drugId, Long lotId, String lotNumber, int quantity) {
        branchLotStocks.put(key(branchId, lotId), new BranchLotStock(branchId, drugId, lotId, lotNumber, quantity));
    }

    public List<LedgerEntry> getLedgerEntries() {
        return new ArrayList<>(ledgerEntries);
    }

    @Override
    public StockAdjustment save(StockAdjustment adjustment) {
        if (adjustment.getId() == null) {
            adjustment.setId(idGenerator.getAndIncrement());
        }
        if (adjustment.getItems() != null) {
            adjustment.getItems().forEach(item -> {
                if (item.getId() == null) {
                    item.setId(itemIdGenerator.getAndIncrement());
                }
                item.setAdjustmentId(adjustment.getId());
            });
        }
        adjustments.put(adjustment.getId(), adjustment);
        return adjustment;
    }

    @Override
    public Optional<StockAdjustment> findById(Long id) {
        return Optional.ofNullable(adjustments.get(id));
    }

    @Override
    public List<StockAdjustment> findAll(Long branchId, String status) {
        return adjustments.values().stream()
                .filter(a -> branchId == null || branchId.equals(a.getBranchId()))
                .filter(a -> status == null || status.isBlank() || status.equalsIgnoreCase(a.getStatus()))
                .sorted(Comparator.comparing(StockAdjustment::getId).reversed())
                .collect(Collectors.toList());
    }

    @Override
    public long nextSequenceForToday(String datePrefix) {
        return sequences.computeIfAbsent(datePrefix, k -> new AtomicLong(0)).incrementAndGet();
    }

    @Override
    public Optional<BranchLotStock> findBranchLotStock(Long branchId, Long lotId) {
        return Optional.ofNullable(branchLotStocks.get(key(branchId, lotId)));
    }

    @Override
    public void updateBranchLotQuantity(Long branchId, Long lotId, int newQuantity) {
        BranchLotStock stock = branchLotStocks.get(key(branchId, lotId));
        if (stock != null) {
            stock.currentQuantity = newQuantity;
        }
    }

    @Override
    public void recordAdjustmentLedger(Long adjustmentId, Long branchId, Long drugId, Long lotId, int deltaQuantity, String reason) {
        ledgerEntries.add(new LedgerEntry(adjustmentId, branchId, drugId, lotId, deltaQuantity, reason));
    }

    private String key(Long branchId, Long lotId) {
        return branchId + ":" + lotId;
    }
}