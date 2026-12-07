package repositories.expiry;

import com.google.inject.ImplementedBy;
import models.expiry.ExpiryAlert;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Giao diện lưu trữ cảnh báo thuốc cận date (BE-36).
 */
@ImplementedBy(JdbcExpiryAlertRepository.class)
public interface ExpiryAlertRepository {

    class DrugLotExpiryRecord {
        public final Long branchId;
        public final Long drugId;
        public final String drugName;
        public final Long lotId;
        public final String lotNumber;
        public LocalDate expiryDate;
        public BigDecimal remainingQuantity;
        public int warningDays;

        public DrugLotExpiryRecord(
                Long branchId,
                Long drugId,
                String drugName,
                Long lotId,
                String lotNumber,
                LocalDate expiryDate,
                BigDecimal remainingQuantity,
                int warningDays
        ) {
            this.branchId = branchId;
            this.drugId = drugId;
            this.drugName = drugName;
            this.lotId = lotId;
            this.lotNumber = lotNumber;
            this.expiryDate = expiryDate;
            this.remainingQuantity = remainingQuantity;
            this.warningDays = warningDays;
        }
    }

    ExpiryAlert save(ExpiryAlert alert);
    Optional<ExpiryAlert> findById(Long id);
    default Optional<ExpiryAlert> findById(Long id, Long branchScope) {
        return findById(id).filter(alert -> branchScope == null || branchScope.equals(alert.getBranchId()));
    }
    Optional<ExpiryAlert> findOpenByBranchAndLot(Long branchId, Long lotId);
    List<ExpiryAlert> findAll(Long branchId, String status, String severity);
    long nextSequenceForToday(String datePrefix);
    List<DrugLotExpiryRecord> findLotRecords(Long branchId);
    Optional<DrugLotExpiryRecord> findLotRecord(Long branchId, Long lotId);
    void updateWarningDays(Long branchId, Long lotId, int newWarningDays, Long updatedBy);
}