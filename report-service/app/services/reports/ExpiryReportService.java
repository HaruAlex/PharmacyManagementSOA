package services.reports;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import javax.inject.Inject;
import javax.inject.Singleton;
import models.reports.expiry.DrugBatchStock;
import models.reports.expiry.ExpiryReportItem;
import models.reports.expiry.ExpiryReportQuery;
import models.reports.expiry.ExpiryReportResponse;
import models.reports.expiry.ExpiryReportSummary;
import models.reports.expiry.ExpiryStatus;
import repositories.reports.ExpiryReportRepository;

/**
 * Service xu ly BE-102: Bao cao thuoc het han, can date.
 * Ket qua ban giao gom danh sach lo thuoc vi pham / sap het han va gia tri ton that.
 */
@Singleton
public class ExpiryReportService {

    private static final int DEFAULT_NEAR_EXPIRY_DAYS = 30;

    private final ExpiryReportRepository repository;

    @Inject
    public ExpiryReportService(ExpiryReportRepository repository) {
        this.repository = repository;
    }

    public ExpiryReportResponse generateExpiryReport(ExpiryReportQuery query) {
        if (query == null) {
            throw new IllegalArgumentException("Tham so truy van bao cao khong duoc null");
        }

        int nearExpiryDays = (query.getNearExpiryDays() == null)
                ? DEFAULT_NEAR_EXPIRY_DAYS
                : query.getNearExpiryDays();
        if (nearExpiryDays < 0) {
            throw new IllegalArgumentException("nearExpiryDays khong duoc nho hon 0");
        }

        LocalDate asOfDate = (query.getAsOfDate() == null)
                ? LocalDate.now(ZoneOffset.UTC)
                : query.getAsOfDate();

        String normalizedKeyword = (query.getKeyword() == null || query.getKeyword().isBlank())
                ? null
                : query.getKeyword().trim().toLowerCase(Locale.ROOT);

        List<ExpiryReportItem> items = new ArrayList<>();
        int expiredCount = 0;
        int nearExpiryCount = 0;
        long totalQuantity = 0L;

        BigDecimal expiredLoss = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal nearExpiryLoss = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        for (DrugBatchStock batch : repository.findAllBatches()) {
            // Bo qua lo khong co ton kho hoac khong khop bo loc chi nhanh / thuoc / tu khoa
            if (batch.getQuantity() <= 0) {
                continue;
            }
            if (!matchesFilter(batch, query.getBranchId(), query.getDrugId(), normalizedKeyword)) {
                continue;
            }

            long daysRemaining = ChronoUnit.DAYS.between(asOfDate, batch.getExpiryDate());
            ExpiryStatus status = classifyStatus(daysRemaining, nearExpiryDays);

            // Chi dua vao bao cao cac lo da het han hoac can date
            if (status == ExpiryStatus.SAFE) {
                continue;
            }

            // Neu co loc theo trang thai cu the (EXPIRED hoac NEAR_EXPIRY) thi ap dung loc
            if (query.getStatusFilter() != null && query.getStatusFilter() != status) {
                continue;
            }

            BigDecimal unitCost = safeMoney(batch.getUnitCost());
            // Gia tri ton that tinh theo so luong ton * gia von cua lo
            BigDecimal itemLoss = unitCost
                    .multiply(BigDecimal.valueOf(batch.getQuantity()))
                    .setScale(2, RoundingMode.HALF_UP);

            items.add(new ExpiryReportItem(
                    batch.getBatchId(),
                    batch.getBranchId(),
                    batch.getBranchName(),
                    batch.getDrugId(),
                    batch.getDrugCode(),
                    batch.getDrugName(),
                    batch.getUnit(),
                    batch.getLotNumber(),
                    batch.getExpiryDate(),
                    daysRemaining,
                    status,
                    batch.getQuantity(),
                    unitCost,
                    itemLoss
            ));

            totalQuantity += batch.getQuantity();
            if (status == ExpiryStatus.EXPIRED) {
                expiredCount++;
                expiredLoss = expiredLoss.add(itemLoss);
            } else if (status == ExpiryStatus.NEAR_EXPIRY) {
                nearExpiryCount++;
                nearExpiryLoss = nearExpiryLoss.add(itemLoss);
            }
        }

        // Uu tien sap xep theo so ngay con lai tang dan (het han / sap het han nhat len dau)
        items.sort(
                Comparator.comparingLong(ExpiryReportItem::getDaysRemaining)
                        .thenComparing(ExpiryReportItem::getDrugName, Comparator.nullsLast(String::compareToIgnoreCase))
        );

        BigDecimal totalLoss = expiredLoss.add(nearExpiryLoss).setScale(2, RoundingMode.HALF_UP);

        ExpiryReportSummary summary = new ExpiryReportSummary(
                items.size(),
                expiredCount,
                nearExpiryCount,
                totalQuantity,
                expiredLoss,
                nearExpiryLoss,
                totalLoss
        );

        return new ExpiryReportResponse(
                query.getBranchId(),
                asOfDate,
                nearExpiryDays,
                Instant.now(),
                summary,
                items
        );
    }

    private ExpiryStatus classifyStatus(long daysRemaining, int nearExpiryDays) {
        if (daysRemaining < 0) {
            return ExpiryStatus.EXPIRED;
        }
        if (daysRemaining <= nearExpiryDays) {
            return ExpiryStatus.NEAR_EXPIRY;
        }
        return ExpiryStatus.SAFE;
    }

    private BigDecimal safeMoney(BigDecimal raw) {
        if (raw == null || raw.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return raw.setScale(2, RoundingMode.HALF_UP);
    }

    private boolean matchesFilter(
            DrugBatchStock batch,
            Integer branchId,
            Long drugId,
            String normalizedKeyword
    ) {
        if (branchId != null && !branchId.equals(batch.getBranchId())) {
            return false;
        }
        if (drugId != null && !drugId.equals(batch.getDrugId())) {
            return false;
        }
        if (normalizedKeyword != null) {
            String code = batch.getDrugCode() == null ? "" : batch.getDrugCode().toLowerCase(Locale.ROOT);
            String name = batch.getDrugName() == null ? "" : batch.getDrugName().toLowerCase(Locale.ROOT);
            String lot = batch.getLotNumber() == null ? "" : batch.getLotNumber().toLowerCase(Locale.ROOT);
            if (!code.contains(normalizedKeyword)
                    && !name.contains(normalizedKeyword)
                    && !lot.contains(normalizedKeyword)) {
                return false;
            }
        }
        return true;
    }
}