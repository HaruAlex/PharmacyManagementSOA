package services;

import models.alerts.LowStockActionRequest;
import models.alerts.LowStockAlert;
import models.alerts.LowStockThresholdRequest;
import repositories.alerts.InMemoryLowStockAlertRepository;
import repositories.alerts.LowStockAlertRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Nghiệp vụ cảnh báo tồn kho tối thiểu (BE-35):
 * - Quét tồn kho và sinh/cập nhật cảnh báo khi currentQuantity < minThreshold
 * - Tự động đóng cảnh báo (DA_XU_LY) nếu tồn kho đã vượt/đạt ngưỡng tối thiểu
 * - Cấu hình lại ngưỡng tối thiểu và xử lý/bỏ qua cảnh báo thủ công
 */
@Singleton
public class LowStockAlertService {

    private final LowStockAlertRepository repository;

    @Inject
    public LowStockAlertService(LowStockAlertRepository repository) {
        this.repository = repository;
    }

    public LowStockAlertService() {
        this(new InMemoryLowStockAlertRepository());
    }

    /**
     * [TEST CONVENIENCE METHOD] Create alert - wrapper for test usage.
     * Production code should use scanLowStock() for automatic generation.
     */
    public Long createAlert(LowStockAlert alert) {
        if (alert == null) {
            throw new IllegalArgumentException("Alert cannot be null");
        }
        
        LowStockAlert saved = repository.save(alert);
        return saved.getId();
    }

    /**
     * [TEST CONVENIENCE METHOD] Ignore alert - simplified signature.
     */
    public void ignoreAlert(Long alertId) {
        ignoreAlert(alertId, null, null, null);
    }

    /**
     * [BE-69] Check stock levels and generate alerts for a branch.
     * This is an alias for scanLowStock() to match test naming.
     */
    public List<LowStockAlert> checkAndGenerateAlerts(Long branchId) {
        return scanLowStock(branchId);
    }

    /**
     * [TEST CONVENIENCE METHOD] Resolve alert - simplified signature.
     */
    public void resolveAlert(Long alertId, Long userId) {
        resolveAlert(alertId, null, null, userId);
    }

    /**
     * Quét tồn kho theo chi nhánh (branchId == null sẽ quét toàn bộ chi nhánh)
     * và trả về danh sách cảnh báo đang mở (DANG_CANH_BAO).
     */
    public List<LowStockAlert> scanLowStock(Long branchId) {
        List<LowStockAlertRepository.StockThresholdRecord> records = repository.findStockRecords(branchId);
        List<LowStockAlert> activeAlerts = new ArrayList<>();
        Instant now = Instant.now();

        for (LowStockAlertRepository.StockThresholdRecord rec : records) {
            Optional<LowStockAlert> existingOpen = repository.findOpenByBranchAndLot(rec.branchId, rec.lotId);

            if (rec.currentQuantity < rec.minThreshold) {
                int shortage = rec.minThreshold - rec.currentQuantity;
                String severity = calculateSeverity(rec.currentQuantity, rec.minThreshold);

                LowStockAlert alert = existingOpen.orElseGet(() -> {
                    LowStockAlert created = new LowStockAlert();
                    created.setAlertCode(generateAlertCode());
                    created.setBranchId(rec.branchId);
                    created.setDrugId(rec.drugId);
                    created.setDrugName(rec.drugName);
                    created.setLotId(rec.lotId);
                    created.setLotNumber(rec.lotNumber);
                    created.setStatus(LowStockAlert.STATUS_OPEN);
                    created.setDetectedAt(now);
                    return created;
                });

                alert.setCurrentQuantity(rec.currentQuantity);
                alert.setMinThreshold(rec.minThreshold);
                alert.setShortageQuantity(shortage);
                alert.setSeverity(severity);
                alert.setUpdatedAt(now);
                activeAlerts.add(repository.save(alert));
            } else if (existingOpen.isPresent()) {
                // Nếu tồn kho đã phục hồi >= ngưỡng tối thiểu thì tự động đánh dấu đã xử lý
                LowStockAlert openAlert = existingOpen.get();
                openAlert.setCurrentQuantity(rec.currentQuantity);
                openAlert.setMinThreshold(rec.minThreshold);
                openAlert.setShortageQuantity(0);
                openAlert.setStatus(LowStockAlert.STATUS_RESOLVED);
                openAlert.setUpdatedAt(now);
                openAlert.setResolvedAt(now);
                repository.save(openAlert);
            }
        }

        return activeAlerts;
    }

    /**
     * Lấy danh sách cảnh báo (tự động quét nếu chưa có cảnh báo nào trong kho in-memory).
     */
    public List<LowStockAlert> getAlerts(Long branchId, String status, String severity) {
        List<LowStockAlert> current = repository.findAll(branchId, status, severity);
        if (current.isEmpty() && repository.findAll(null, null, null).isEmpty()) {
            scanLowStock(branchId);
            return repository.findAll(branchId, status, severity);
        }
        return current;
    }

    public Optional<LowStockAlert> getAlertById(Long id, Long branchScope) {
        return repository.findById(id)
                .filter(alert -> branchScope == null || branchScope.equals(alert.getBranchId()));
    }

    /**
     * Cập nhật ngưỡng tồn tối thiểu cho lô thuốc tại chi nhánh và quét lại cảnh báo.
     */
    public List<LowStockAlert> updateThreshold(LowStockThresholdRequest req, Long branchId) {
        if (req == null || branchId == null || req.getLotId() == null) {
            throw new IllegalArgumentException("branchId and lotId are required");
        }
        if (req.getMinThreshold() < 0) {
            throw new IllegalArgumentException("minThreshold không được nhỏ hơn 0");
        }

        repository.findStockRecord(branchId, req.getLotId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Không tìm thấy lô #" + req.getLotId() + " tại chi nhánh #" + branchId));

        repository.updateMinThreshold(branchId, req.getLotId(), req.getMinThreshold());
        return scanLowStock(branchId);
    }

    /**
     * Đánh dấu cảnh báo là đã xử lý (DA_XU_LY).
     */
    public LowStockAlert resolveAlert(Long id, Long branchScope, LowStockActionRequest req, Long actorId) {
        LowStockAlert alert = getAlertById(id, branchScope)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy cảnh báo #" + id));

        if (!LowStockAlert.STATUS_OPEN.equals(alert.getStatus())) {
            throw new IllegalStateException("Chỉ có thể xử lý cảnh báo đang ở trạng thái " + LowStockAlert.STATUS_OPEN);
        }

        Instant now = Instant.now();
        alert.setStatus(LowStockAlert.STATUS_RESOLVED);
        alert.setResolvedBy(actorId);
        if (req != null) {
            if (req.getNote() != null && !req.getNote().isBlank()) {
                alert.setNote(req.getNote());
            }
        }
        alert.setUpdatedAt(now);
        alert.setResolvedAt(now);
        return repository.save(alert);
    }

    /**
     * Bỏ qua cảnh báo đang mở (BO_QUA).
     */
    public LowStockAlert ignoreAlert(Long id, Long branchScope, LowStockActionRequest req, Long actorId) {
        LowStockAlert alert = getAlertById(id, branchScope)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy cảnh báo #" + id));

        if (!LowStockAlert.STATUS_OPEN.equals(alert.getStatus())) {
            throw new IllegalStateException("Chỉ có thể bỏ qua cảnh báo đang ở trạng thái " + LowStockAlert.STATUS_OPEN);
        }

        Instant now = Instant.now();
        alert.setStatus(LowStockAlert.STATUS_IGNORED);
        alert.setResolvedBy(actorId);
        if (req != null) {
            if (req.getNote() != null && !req.getNote().isBlank()) {
                alert.setNote(req.getNote());
            }
        }
        alert.setUpdatedAt(now);
        alert.setResolvedAt(now);
        return repository.save(alert);
    }

    /**
     * Phân loại mức độ cảnh báo:
     * - currentQuantity == 0: HET_HANG
     * - currentQuantity <= minThreshold / 2: KHAN_CAP
     * - còn lại (< minThreshold): DUOI_NGUONG
     */
    private String calculateSeverity(int currentQuantity, int minThreshold) {
        if (currentQuantity <= 0) {
            return LowStockAlert.SEVERITY_OUT_OF_STOCK;
        }
        if (currentQuantity * 2 <= minThreshold) {
            return LowStockAlert.SEVERITY_CRITICAL;
        }
        return LowStockAlert.SEVERITY_LOW;
    }

    private String generateAlertCode() {
        String datePart = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        long seq = repository.nextSequenceForToday(datePart);
        return String.format("CB-%s-%04d", datePart, seq);
    }
}