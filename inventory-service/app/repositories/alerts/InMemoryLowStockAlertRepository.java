package repositories.alerts;

import models.alerts.LowStockAlert;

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
 * Triển khai Repository in-memory cho BE-35 khi chưa có DB thật.
 * Tự động seed dữ liệu mẫu gồm cả lô hết hàng, lô dưới ngưỡng và lô đủ tồn.
 */
@Singleton
public class InMemoryLowStockAlertRepository implements LowStockAlertRepository {

    private final Map<Long, LowStockAlert> alerts = new ConcurrentHashMap<>();
    private final Map<String, StockThresholdRecord> stockRecords = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> sequences = new ConcurrentHashMap<>();
    private final AtomicLong idGenerator = new AtomicLong(1);

    public InMemoryLowStockAlertRepository() {
        // Seed 1: Lô hết hàng (0 < ngưỡng 20) -> mức HET_HANG
        seedStock(1L, 101L, "Paracetamol 500mg", 201L, "LOT-PARA-01", 0, 20);
        // Seed 2: Lô dưới ngưỡng tối thiểu (12 < ngưỡng 30) -> mức KHAN_CAP hoặc DUOI_NGUONG
        seedStock(1L, 102L, "Amoxicillin 500mg", 202L, "LOT-AMOX-02", 12, 30);
        // Seed 3: Lô tồn an toàn (150 >= ngưỡng 40) -> không cảnh báo
        seedStock(1L, 103L, "Vitamin C 1000mg", 203L, "LOT-VITC-03", 150, 40);
        // Seed 4: Chi nhánh 2 có lô dưới ngưỡng (5 < ngưỡng 25)
        seedStock(2L, 101L, "Paracetamol 500mg", 204L, "LOT-PARA-04", 5, 25);
    }

    /**
     * Hàm tiện ích seed dữ liệu tồn kho + ngưỡng mẫu cho test hoặc chạy thử API.
     */
    public void seedStock(
            Long branchId,
            Long drugId,
            String drugName,
            Long lotId,
            String lotNumber,
            int currentQuantity,
            int minThreshold
    ) {
        stockRecords.put(
                key(branchId, lotId),
                new StockThresholdRecord(branchId, drugId, drugName, lotId, lotNumber, currentQuantity, minThreshold)
        );
    }

    @Override
    public LowStockAlert save(LowStockAlert alert) {
        if (alert.getId() == null) {
            alert.setId(idGenerator.getAndIncrement());
        }
        alerts.put(alert.getId(), alert);
        return alert;
    }

    @Override
    public Optional<LowStockAlert> findById(Long id) {
        return Optional.ofNullable(alerts.get(id));
    }

    @Override
    public Optional<LowStockAlert> findOpenByBranchAndLot(Long branchId, Long lotId) {
        return alerts.values().stream()
                .filter(a -> branchId.equals(a.getBranchId()) && lotId.equals(a.getLotId()))
                .filter(a -> LowStockAlert.STATUS_OPEN.equals(a.getStatus()))
                .findFirst();
    }

    @Override
    public List<LowStockAlert> findAll(Long branchId, String status, String severity) {
        return alerts.values().stream()
                .filter(a -> branchId == null || branchId.equals(a.getBranchId()))
                .filter(a -> status == null || status.isBlank() || status.equalsIgnoreCase(a.getStatus()))
                .filter(a -> severity == null || severity.isBlank() || severity.equalsIgnoreCase(a.getSeverity()))
                .sorted(Comparator.comparing(LowStockAlert::getId).reversed())
                .collect(Collectors.toList());
    }

    @Override
    public long nextSequenceForToday(String datePrefix) {
        return sequences.computeIfAbsent(datePrefix, k -> new AtomicLong(0)).incrementAndGet();
    }

    @Override
    public List<StockThresholdRecord> findStockRecords(Long branchId) {
        return stockRecords.values().stream()
                .filter(r -> branchId == null || branchId.equals(r.branchId))
                .collect(Collectors.toList());
    }

    @Override
    public Optional<StockThresholdRecord> findStockRecord(Long branchId, Long lotId) {
        return Optional.ofNullable(stockRecords.get(key(branchId, lotId)));
    }

    @Override
    public void updateMinThreshold(Long branchId, Long lotId, int newThreshold) {
        StockThresholdRecord record = stockRecords.get(key(branchId, lotId));
        if (record != null) {
            record.minThreshold = newThreshold;
        }
    }

    private String key(Long branchId, Long lotId) {
        return branchId + ":" + lotId;
    }
}