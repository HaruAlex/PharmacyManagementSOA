package services.reports;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import javax.inject.Inject;
import javax.inject.Singleton;
import models.reports.transfer.StockTransferRecord;
import models.reports.transfer.StockTransferReportItem;
import models.reports.transfer.StockTransferReportQuery;
import models.reports.transfer.StockTransferReportResponse;
import models.reports.transfer.StockTransferReportSummary;
import models.reports.transfer.TransferReportStatus;
import repositories.reports.StockTransferReportRepository;

/**
 * Service xu ly BE-103: Bao cao chuyen kho.
 * Tong hop danh sach phieu chuyen kho, so luong hang dang chuyen (IN_TRANSIT)
 * va chenh lech so luong + gia tri chenh lech.
 */
@Singleton
public class StockTransferReportService {

    private final StockTransferReportRepository repository;

    @Inject
    public StockTransferReportService(StockTransferReportRepository repository) {
        this.repository = repository;
    }

    public StockTransferReportResponse generateTransferReport(StockTransferReportQuery query) {
        if (query == null) {
            throw new IllegalArgumentException("Tham so truy van bao cao chuyen kho khong duoc null");
        }

        Instant fromDate = query.getFromDate();
        Instant toDate = query.getToDate();
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("fromDate khong duoc lon hon toDate");
        }

        String normalizedKeyword = (query.getKeyword() == null || query.getKeyword().isBlank())
                ? null
                : query.getKeyword().trim().toLowerCase(Locale.ROOT);

        List<StockTransferReportItem> items = new ArrayList<>();
        int inTransitCount = 0;
        int discrepancyCount = 0;
        int completedCount = 0;
        long totalShippedQty = 0L;
        long totalReceivedQty = 0L;
        long totalInTransitQty = 0L;
        long totalAbsDiscrepancyQty = 0L;
        BigDecimal totalDiscrepancyValue = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        for (StockTransferRecord record : repository.findAllTransfers()) {
            // Loc theo chi nhanh (nguon hoac dich), ma thuoc, tu khoa va khoang thoi gian xuat
            if (!matchesFilter(record, query.getBranchId(), query.getDrugId(), normalizedKeyword, fromDate, toDate)) {
                continue;
            }

            long shipped = Math.max(0L, record.getShippedQuantity());
            long received = Math.max(0L, record.getReceivedQuantity());

            // Xac dinh trang thai phieu:
            // - Chua nhan (received == 0 va chua co receivedAt) -> IN_TRANSIT (hang dang chuyen)
            // - Da nhan va received != shipped -> DISCREPANCY (co chenh lech)
            // - Con lai (received == shipped) -> COMPLETED
            TransferReportStatus status = resolveStatus(record, shipped, received);

            // Hang dang chuyen: so luong chua nhan hoan tat khi phieu dang IN_TRANSIT
            long inTransitQty = (status == TransferReportStatus.IN_TRANSIT)
                    ? Math.max(0L, shipped - received)
                    : 0L;

            // Chenh lech so luong: phieu da doi soat nhan hang tinh theo received - shipped
            long discrepancyQty = (status == TransferReportStatus.IN_TRANSIT)
                    ? 0L
                    : (received - shipped);

            long absDiscrepancyQty = Math.abs(discrepancyQty);
            BigDecimal unitCost = safeMoney(record.getUnitCost());
            BigDecimal discrepancyValue = unitCost
                    .multiply(BigDecimal.valueOf(absDiscrepancyQty))
                    .setScale(2, RoundingMode.HALF_UP);

            if (query.isOnlyDiscrepancy() && absDiscrepancyQty == 0) {
                continue;
            }
            if (query.getStatusFilter() != null && query.getStatusFilter() != status) {
                continue;
            }

            items.add(new StockTransferReportItem(
                    record.getTransferId(),
                    record.getTransferCode(),
                    record.getSourceBranchId(),
                    record.getSourceBranchName(),
                    record.getTargetBranchId(),
                    record.getTargetBranchName(),
                    record.getDrugId(),
                    record.getDrugCode(),
                    record.getDrugName(),
                    record.getUnit(),
                    record.getLotNumber(),
                    shipped,
                    received,
                    inTransitQty,
                    discrepancyQty,
                    unitCost,
                    discrepancyValue,
                    status,
                    record.getShippedAt(),
                    record.getReceivedAt()
            ));

            totalShippedQty += shipped;
            totalReceivedQty += received;
            totalInTransitQty += inTransitQty;
            totalAbsDiscrepancyQty += absDiscrepancyQty;
            totalDiscrepancyValue = totalDiscrepancyValue.add(discrepancyValue).setScale(2, RoundingMode.HALF_UP);

            if (status == TransferReportStatus.IN_TRANSIT) {
                inTransitCount++;
            } else if (status == TransferReportStatus.DISCREPANCY) {
                discrepancyCount++;
            } else {
                completedCount++;
            }
        }

        // Sap xep theo thoi diem xuat phieu moi nhat truoc, sau do theo ma phieu
        items.sort(
                Comparator.comparing(StockTransferReportItem::getShippedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(StockTransferReportItem::getTransferCode, Comparator.nullsLast(String::compareToIgnoreCase))
        );

        StockTransferReportSummary summary = new StockTransferReportSummary(
                items.size(),
                inTransitCount,
                discrepancyCount,
                completedCount,
                totalShippedQty,
                totalReceivedQty,
                totalInTransitQty,
                totalAbsDiscrepancyQty,
                totalDiscrepancyValue
        );

        return new StockTransferReportResponse(
                query.getBranchId(),
                fromDate,
                toDate,
                Instant.now(),
                summary,
                items
        );
    }

    private TransferReportStatus resolveStatus(StockTransferRecord record, long shipped, long received) {
        if (received == 0 && record.getReceivedAt() == null) {
            return TransferReportStatus.IN_TRANSIT;
        }
        if (shipped != received) {
            return TransferReportStatus.DISCREPANCY;
        }
        return TransferReportStatus.COMPLETED;
    }

    private BigDecimal safeMoney(BigDecimal raw) {
        if (raw == null || raw.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return raw.setScale(2, RoundingMode.HALF_UP);
    }

    private boolean matchesFilter(
            StockTransferRecord record,
            Integer branchId,
            Long drugId,
            String normalizedKeyword,
            Instant fromDate,
            Instant toDate
    ) {
        if (branchId != null) {
            boolean matchSource = branchId.equals(record.getSourceBranchId());
            boolean matchTarget = branchId.equals(record.getTargetBranchId());
            if (!matchSource && !matchTarget) {
                return false;
            }
        }
        if (drugId != null && !drugId.equals(record.getDrugId())) {
            return false;
        }
        if (fromDate != null && record.getShippedAt() != null && record.getShippedAt().isBefore(fromDate)) {
            return false;
        }
        if (toDate != null && record.getShippedAt() != null && record.getShippedAt().isAfter(toDate)) {
            return false;
        }
        if (normalizedKeyword != null) {
            String code = record.getTransferCode() == null ? "" : record.getTransferCode().toLowerCase(Locale.ROOT);
            String drugCode = record.getDrugCode() == null ? "" : record.getDrugCode().toLowerCase(Locale.ROOT);
            String drugName = record.getDrugName() == null ? "" : record.getDrugName().toLowerCase(Locale.ROOT);
            String lot = record.getLotNumber() == null ? "" : record.getLotNumber().toLowerCase(Locale.ROOT);
            if (!code.contains(normalizedKeyword)
                    && !drugCode.contains(normalizedKeyword)
                    && !drugName.contains(normalizedKeyword)
                    && !lot.contains(normalizedKeyword)) {
                return false;
            }
        }
        return true;
    }
}