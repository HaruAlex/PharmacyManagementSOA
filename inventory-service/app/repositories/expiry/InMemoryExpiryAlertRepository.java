package repositories.expiry;

import models.expiry.ExpiryAlert;

import javax.inject.Singleton;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * Repository in-memory tự seed dữ liệu mẫu cho BE-36 khi chưa nối DB thật.
 */
@Singleton
public class InMemoryExpiryAlertRepository implements ExpiryAlertRepository {

    private final Map<Long, ExpiryAlert> alerts = new ConcurrentHashMap<>();
    private final Map<String, DrugLotExpiryRecord> lotRecords = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> sequences = new ConcurrentHashMap<>();
    private final AtomicLong idGenerator = new AtomicLong(1);

    public InMemoryExpiryAlertRepository() {
        LocalDate today = LocalDate.now();
        seedLot(1L, 101L, "Paracetamol 500mg", 301L, "EXP-LOT-01", today.minusDays(5), 25, 90);
        seedLot(1L, 102L, "Cefuroxime 250mg", 302L, "EXP-LOT-02", today.plusDays(12), 40, 90);
        seedLot(1L, 103L, "Omeprazole 20mg", 303L, "EXP-LOT-03", today.plusDays(50), 80, 90);
        seedLot(1L, 104L, "Vitamin B Complex", 304L, "EXP-LOT-04", today.plusDays(240), 120, 90);
        seedLot(2L, 102L, "Cefuroxime 250mg", 305L, "EXP-LOT-05", today.plusDays(18), 30, 60);
    }

    public void seedLot(
            Long branchId,
            Long drugId,
            String drugName,
            Long lotId,
            String lotNumber,
            LocalDate expiryDate,
            int remainingQuantity,
            int warningDays
    ) {
        lotRecords.put(
                key(branchId, lotId),
                new DrugLotExpiryRecord(
                        branchId, drugId, drugName, lotId, lotNumber, expiryDate,
                        BigDecimal.valueOf(remainingQuantity), warningDays
                )
        );
    }

    @Override
    public ExpiryAlert save(ExpiryAlert alert) {
        if (alert.getId() == null) {
            alert.setId(idGenerator.getAndIncrement());
        }
        alerts.put(alert.getId(), alert);
        return alert;
    }

    @Override
    public Optional<ExpiryAlert> findById(Long id) {
        return Optional.ofNullable(alerts.get(id));
    }

    @Override
    public Optional<ExpiryAlert> findOpenByBranchAndLot(Long branchId, Long lotId) {
        return alerts.values().stream()
                .filter(a -> branchId.equals(a.getBranchId()) && lotId.equals(a.getLotId()))
                .filter(a -> ExpiryAlert.STATUS_OPEN.equals(a.getStatus()))
                .findFirst();
    }

    @Override
    public List<ExpiryAlert> findAll(Long branchId, String status, String severity) {
        return alerts.values().stream()
                .filter(a -> branchId == null || branchId.equals(a.getBranchId()))
                .filter(a -> status == null || status.isBlank() || status.equalsIgnoreCase(a.getStatus()))
                .filter(a -> severity == null || severity.isBlank() || severity.equalsIgnoreCase(a.getSeverity()))
                .sorted(Comparator.comparing(ExpiryAlert::getDaysRemaining))
                .collect(Collectors.toList());
    }

    @Override
    public long nextSequenceForToday(String datePrefix) {
        return sequences.computeIfAbsent(datePrefix, k -> new AtomicLong(0)).incrementAndGet();
    }

    @Override
    public List<DrugLotExpiryRecord> findLotRecords(Long branchId) {
        return lotRecords.values().stream()
                .filter(r -> branchId == null || branchId.equals(r.branchId))
                .collect(Collectors.toList());
    }

    @Override
    public Optional<DrugLotExpiryRecord> findLotRecord(Long branchId, Long lotId) {
        return Optional.ofNullable(lotRecords.get(key(branchId, lotId)));
    }

    @Override
    public void updateWarningDays(Long branchId, Long lotId, int newWarningDays, Long updatedBy) {
        DrugLotExpiryRecord record = lotRecords.get(key(branchId, lotId));
        if (record != null) {
            record.warningDays = newWarningDays;
        }
    }

    private String key(Long branchId, Long lotId) {
        return branchId + ":" + lotId;
    }
}