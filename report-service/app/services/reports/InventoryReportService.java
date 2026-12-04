package services.reports;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;
import models.reports.inventory.InventoryReportItem;
import models.reports.inventory.InventoryReportQuery;
import models.reports.inventory.InventoryReportResponse;
import models.reports.inventory.InventoryReportSummary;
import models.reports.inventory.StockLedgerEntry;
import repositories.reports.InventoryReportRepository;

/**
 * Tính báo cáo tồn kho theo kỳ (BE-99):
 * Tồn cuối kỳ = Tồn đầu kỳ + Nhập - Xuất.
 */
@Singleton
public class InventoryReportService {

    private final InventoryReportRepository repository;

    @Inject
    public InventoryReportService(InventoryReportRepository repository) {
        this.repository = repository;
    }

    public InventoryReportResponse generatePeriodReport(InventoryReportQuery query) {
        if (query == null) {
            throw new IllegalArgumentException("Tham số truy vấn báo cáo không được null");
        }

        Instant fromDate = query.getFromDate();
        Instant toDate = query.getToDate();
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("fromDate không được lớn hơn toDate");
        }

        String normalizedKeyword = (query.getKeyword() == null || query.getKeyword().isBlank())
                ? null
                : query.getKeyword().trim().toLowerCase(Locale.ROOT);

        Map<String, ItemAccumulator> accumulators = new LinkedHashMap<>();

        for (StockLedgerEntry entry : repository.findAllMovements()) {
            if (!matchesFilter(entry, query.getBranchId(), query.getDrugId(), normalizedKeyword)) {
                continue;
            }

            String key = buildGroupKey(entry, query.isGroupByLot());
            ItemAccumulator acc = accumulators.computeIfAbsent(
                    key,
                    k -> new ItemAccumulator(entry, query.isGroupByLot())
            );

            Instant occurredAt = entry.getOccurredAt();
            long qty = Math.max(0L, entry.getQuantity());

            // 1. Tồn đầu kỳ: các phát sinh trước fromDate
            if (fromDate != null && occurredAt.isBefore(fromDate)) {
                acc.openingStock += entry.getSignedQuantity();
                continue;
            }

            // 2. Trong kỳ [fromDate, toDate]: tính Nhập và Xuất
            boolean afterOrAtFrom = (fromDate == null) || !occurredAt.isBefore(fromDate);
            boolean beforeOrAtTo = (toDate == null) || !occurredAt.isAfter(toDate);

            if (afterOrAtFrom && beforeOrAtTo) {
                if (entry.getMovementType().isInbound()) {
                    acc.inboundStock += qty;
                } else if (entry.getMovementType().isOutbound()) {
                    acc.outboundStock += qty;
                }
            }
        }

        List<InventoryReportItem> items = new ArrayList<>();
        long sumOpening = 0L;
        long sumInbound = 0L;
        long sumOutbound = 0L;
        long sumClosing = 0L;

        for (ItemAccumulator acc : accumulators.values()) {
            long closingStock = acc.openingStock + acc.inboundStock - acc.outboundStock;

            items.add(new InventoryReportItem(
                    acc.branchId,
                    acc.branchName,
                    acc.drugId,
                    acc.drugCode,
                    acc.drugName,
                    acc.unit,
                    acc.lotNumber,
                    acc.openingStock,
                    acc.inboundStock,
                    acc.outboundStock,
                    closingStock
            ));

            sumOpening += acc.openingStock;
            sumInbound += acc.inboundStock;
            sumOutbound += acc.outboundStock;
            sumClosing += closingStock;
        }

        items.sort(
                Comparator.comparing(InventoryReportItem::getBranchId, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(InventoryReportItem::getDrugName, Comparator.nullsLast(String::compareToIgnoreCase))
                        .thenComparing(InventoryReportItem::getLotNumber, Comparator.nullsLast(String::compareToIgnoreCase))
        );

        InventoryReportSummary summary = new InventoryReportSummary(
                items.size(),
                sumOpening,
                sumInbound,
                sumOutbound,
                sumClosing
        );

        return new InventoryReportResponse(
                query.getBranchId(),
                fromDate,
                toDate,
                Instant.now(),
                summary,
                items
        );
    }

    private boolean matchesFilter(
            StockLedgerEntry entry,
            Integer branchId,
            Long drugId,
            String normalizedKeyword
    ) {
        if (branchId != null && !branchId.equals(entry.getBranchId())) {
            return false;
        }
        if (drugId != null && !drugId.equals(entry.getDrugId())) {
            return false;
        }
        if (normalizedKeyword != null) {
            String code = entry.getDrugCode() == null ? "" : entry.getDrugCode().toLowerCase(Locale.ROOT);
            String name = entry.getDrugName() == null ? "" : entry.getDrugName().toLowerCase(Locale.ROOT);
            String lot = entry.getLotNumber() == null ? "" : entry.getLotNumber().toLowerCase(Locale.ROOT);
            if (!code.contains(normalizedKeyword)
                    && !name.contains(normalizedKeyword)
                    && !lot.contains(normalizedKeyword)) {
                return false;
            }
        }
        return true;
    }

    private String buildGroupKey(StockLedgerEntry entry, boolean groupByLot) {
        String base = entry.getBranchId() + "::" + entry.getDrugId();
        return groupByLot ? (base + "::" + safeLot(entry.getLotNumber())) : base;
    }

    private static String safeLot(String lot) {
        return (lot == null || lot.isBlank()) ? "ALL_LOTS" : lot.trim();
    }

    private static final class ItemAccumulator {
        final Integer branchId;
        final String branchName;
        final Long drugId;
        final String drugCode;
        final String drugName;
        final String unit;
        final String lotNumber;
        long openingStock = 0L;
        long inboundStock = 0L;
        long outboundStock = 0L;

        ItemAccumulator(StockLedgerEntry first, boolean groupByLot) {
            this.branchId = first.getBranchId();
            this.branchName = first.getBranchName();
            this.drugId = first.getDrugId();
            this.drugCode = first.getDrugCode();
            this.drugName = first.getDrugName();
            this.unit = first.getUnit();
            this.lotNumber = groupByLot ? safeLot(first.getLotNumber()) : null;
        }
    }
}