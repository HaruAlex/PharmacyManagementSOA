package repositories.fefo;

import models.fefo.FefoOperationResult;

import javax.inject.Singleton;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Triển khai Repository in-memory cho BE-37 khi chưa có DB thật.
 * Tự seed các lô thuốc với nhiều mốc hạn dùng để kiểm thử FEFO và hoàn tồn ngay.
 */
@Singleton
public class InMemoryFefoRepository implements FefoRepository {

    private final Map<Long, StockLotRecord> lotsById = new ConcurrentHashMap<>();
    private final Map<String, FefoOperationResult> operationsByRef = new ConcurrentHashMap<>();

    public InMemoryFefoRepository() {
        LocalDate today = LocalDate.now();
        // Thuốc 101 (Chi nhánh 1): có lô đã hết hạn (-3 ngày), lô cận date (+15 ngày) và lô xa hạn (+120 ngày)
        seedLot(1L, 101L, "Paracetamol 500mg", 501L, "LOT-EXP-OLD", today.minusDays(3), 50);
        seedLot(1L, 101L, "Paracetamol 500mg", 502L, "LOT-FEFO-01", today.plusDays(15), 20);
        seedLot(1L, 101L, "Paracetamol 500mg", 503L, "LOT-FEFO-02", today.plusDays(120), 60);

        // Thuốc 102 (Chi nhánh 1): chỉ có 1 lô còn hạn (+45 ngày) tồn 30
        seedLot(1L, 102L, "Amoxicillin 500mg", 504L, "LOT-FEFO-03", today.plusDays(45), 30);

        // Thuốc 101 (Chi nhánh 2): lô còn hạn (+25 ngày) tồn 40
        seedLot(2L, 101L, "Paracetamol 500mg", 505L, "LOT-BR2-01", today.plusDays(25), 40);
    }

    public void seedLot(
            Long branchId,
            Long drugId,
            String drugName,
            Long lotId,
            String lotNumber,
            LocalDate expiryDate,
            int quantity
    ) {
        lotsById.put(
                lotId,
                new StockLotRecord(branchId, drugId, drugName, lotId, lotNumber, expiryDate, quantity)
        );
    }

    @Override
    public List<StockLotRecord> findLotsByBranchAndDrugOrderByExpiryAsc(Long branchId, Long drugId) {
        return lotsById.values().stream()
                .filter(l -> branchId.equals(l.branchId) && drugId.equals(l.drugId))
                .sorted(Comparator.comparing(l -> l.expiryDate))
                .collect(Collectors.toList());
    }

    @Override
    public Optional<StockLotRecord> findLotById(Long lotId) {
        return Optional.ofNullable(lotsById.get(lotId));
    }

    @Override
    public void saveLot(StockLotRecord lot) {
        lotsById.put(lot.lotId, lot);
    }

    @Override
    public FefoOperationResult saveOperation(FefoOperationResult operation) {
        operationsByRef.put(operation.getReferenceCode(), operation);
        return operation;
    }

    @Override
    public Optional<FefoOperationResult> findOperationByReferenceCode(String referenceCode) {
        return Optional.ofNullable(operationsByRef.get(referenceCode));
    }
}