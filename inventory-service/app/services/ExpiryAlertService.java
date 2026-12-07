package services;

import models.alerts.LowStockActionRequest;
import models.expiry.ExpiryAlert;
import models.expiry.ExpiryWindowRequest;
import repositories.expiry.ExpiryAlertRepository;
import repositories.expiry.InMemoryExpiryAlertRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Nghiệp vụ cảnh báo thuốc cận date / hết hạn sử dụng (BE-36).
 */
@Singleton
public class ExpiryAlertService {

    private final ExpiryAlertRepository repository;

    @Inject
    public ExpiryAlertService(ExpiryAlertRepository repository) {
        this.repository = repository;
    }

    public ExpiryAlertService() {
        this(new InMemoryExpiryAlertRepository());
    }

    public List<ExpiryAlert> scanExpiryAlerts(Long branchId) {
        List<ExpiryAlertRepository.DrugLotExpiryRecord> records = repository.findLotRecords(branchId);
        List<ExpiryAlert> activeAlerts = new ArrayList<>();
        LocalDate today = LocalDate.now();
        Instant now = Instant.now();

        for (ExpiryAlertRepository.DrugLotExpiryRecord rec : records) {
            long daysRemaining = ChronoUnit.DAYS.between(today, rec.expiryDate);
            Optional<ExpiryAlert> existingOpen = repository.findOpenByBranchAndLot(rec.branchId, rec.lotId);

            boolean shouldAlert = rec.remainingQuantity.signum() > 0 && daysRemaining <= rec.warningDays;

            if (shouldAlert) {
                String severity = calculateSeverity(daysRemaining);

                ExpiryAlert alert = existingOpen.orElseGet(() -> {
                    ExpiryAlert created = new ExpiryAlert();
                    created.setAlertCode(generateAlertCode());
                    created.setBranchId(rec.branchId);
                    created.setDrugId(rec.drugId);
                    created.setDrugName(rec.drugName);
                    created.setLotId(rec.lotId);
                    created.setLotNumber(rec.lotNumber);
                    created.setStatus(ExpiryAlert.STATUS_OPEN);
                    created.setDetectedAt(now);
                    return created;
                });

                alert.setExpiryDate(rec.expiryDate);
                alert.setDaysRemaining(daysRemaining);
                alert.setRemainingQuantity(rec.remainingQuantity);
                alert.setSeverity(severity);
                alert.setUpdatedAt(now);
                activeAlerts.add(repository.save(alert));
            } else if (existingOpen.isPresent()) {
                ExpiryAlert openAlert = existingOpen.get();
                openAlert.setExpiryDate(rec.expiryDate);
                openAlert.setDaysRemaining(daysRemaining);
                openAlert.setRemainingQuantity(rec.remainingQuantity);
                openAlert.setStatus(ExpiryAlert.STATUS_RESOLVED);
                openAlert.setUpdatedAt(now);
                openAlert.setResolvedAt(now);
                repository.save(openAlert);
            }
        }

        return activeAlerts;
    }

    public List<ExpiryAlert> getAlerts(Long branchId, String status, String severity) {
        List<ExpiryAlert> current = repository.findAll(branchId, status, severity);
        if (current.isEmpty() && repository.findAll(null, null, null).isEmpty()) {
            scanExpiryAlerts(branchId);
            return repository.findAll(branchId, status, severity);
        }
        return current;
    }

    public Optional<ExpiryAlert> getAlertById(Long id, Long branchScope) {
        return repository.findById(id, branchScope);
    }

    public List<ExpiryAlert> updateWarningWindow(ExpiryWindowRequest req) {
        if (req == null || req.getBranchId() == null || req.getLotId() == null) {
            throw new IllegalArgumentException("branchId và lotId không được để trống");
        }
        if (req.getWarningDays() <= 0) {
            throw new IllegalArgumentException("warningDays phải lớn hơn 0");
        }
        if (req.getUpdatedBy() == null || req.getUpdatedBy() <= 0) {
            throw new IllegalArgumentException("updatedBy không hợp lệ");
        }

        repository.findLotRecord(req.getBranchId(), req.getLotId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Không tìm thấy lô #" + req.getLotId() + " tại chi nhánh #" + req.getBranchId()));

        repository.updateWarningDays(req.getBranchId(), req.getLotId(), req.getWarningDays(), req.getUpdatedBy());
        return scanExpiryAlerts(req.getBranchId());
    }

    public ExpiryAlert resolveAlert(Long id, Long branchScope, LowStockActionRequest req) {
        ExpiryAlert alert = repository.findById(id, branchScope)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy cảnh báo #" + id));

        if (!ExpiryAlert.STATUS_OPEN.equals(alert.getStatus())) {
            throw new IllegalStateException("Chỉ có thể xử lý cảnh báo đang ở trạng thái " + ExpiryAlert.STATUS_OPEN);
        }

        Instant now = Instant.now();
        alert.setStatus(ExpiryAlert.STATUS_RESOLVED);
        if (req != null) {
            alert.setResolvedBy(req.getActorId());
            if (req.getNote() != null && !req.getNote().isBlank()) {
                alert.setNote(req.getNote());
            }
        }
        alert.setUpdatedAt(now);
        alert.setResolvedAt(now);
        return repository.save(alert);
    }

    public ExpiryAlert ignoreAlert(Long id, Long branchScope, LowStockActionRequest req) {
        ExpiryAlert alert = repository.findById(id, branchScope)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy cảnh báo #" + id));

        if (!ExpiryAlert.STATUS_OPEN.equals(alert.getStatus())) {
            throw new IllegalStateException("Chỉ có thể bỏ qua cảnh báo đang ở trạng thái " + ExpiryAlert.STATUS_OPEN);
        }

        Instant now = Instant.now();
        alert.setStatus(ExpiryAlert.STATUS_IGNORED);
        if (req != null) {
            alert.setResolvedBy(req.getActorId());
            if (req.getNote() != null && !req.getNote().isBlank()) {
                alert.setNote(req.getNote());
            }
        }
        alert.setUpdatedAt(now);
        alert.setResolvedAt(now);
        return repository.save(alert);
    }

    private String calculateSeverity(long daysRemaining) {
        if (daysRemaining <= 0) {
            return ExpiryAlert.SEVERITY_EXPIRED;
        }
        if (daysRemaining <= 30) {
            return ExpiryAlert.SEVERITY_CRITICAL;
        }
        return ExpiryAlert.SEVERITY_WARNING;
    }

    private String generateAlertCode() {
        String datePart = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        long seq = repository.nextSequenceForToday(datePart);
        return String.format("EXP-%s-%04d", datePart, seq);
    }
}