package repositories.reports;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.inject.Singleton;
import models.reports.inventory.StockLedgerEntry;
import models.reports.inventory.StockMovementType;

/**
 * Dữ liệu mẫu trong bộ nhớ phục vụ kiểm thử nhanh và chạy unit test.
 */
@Singleton
public class InMemoryInventoryReportRepository implements InventoryReportRepository {

    private final List<StockLedgerEntry> entries;

    public InMemoryInventoryReportRepository() {
        List<StockLedgerEntry> seed = new ArrayList<>();

        Instant beforePeriod = Instant.parse("2026-11-20T08:00:00Z");
        Instant day1 = Instant.parse("2026-12-01T09:00:00Z");
        Instant day2 = Instant.parse("2026-12-02T14:30:00Z");
        Instant day3 = Instant.parse("2026-12-03T16:15:00Z");
        Instant afterPeriod = Instant.parse("2026-12-10T10:00:00Z");

        // Chi nhánh 1 - Paracetamol 500mg: đầu kỳ 170, nhập 100, xuất 55, cuối kỳ 215
        seed.add(new StockLedgerEntry(
                "MOV-001", 1, "Chi nhánh Quy Nhơn - Trung tâm",
                101L, "MED-PARA-500", "Paracetamol 500mg", "Hộp", "LOT-P01",
                StockMovementType.IMPORT_PURCHASE, 200L, beforePeriod, "PO-1001", "Nhập đầu kỳ"
        ));
        seed.add(new StockLedgerEntry(
                "MOV-002", 1, "Chi nhánh Quy Nhơn - Trung tâm",
                101L, "MED-PARA-500", "Paracetamol 500mg", "Hộp", "LOT-P01",
                StockMovementType.SALE_OUT, 30L, beforePeriod.plusSeconds(3600), "INV-9001", "Xuất trước kỳ"
        ));
        seed.add(new StockLedgerEntry(
                "MOV-003", 1, "Chi nhánh Quy Nhơn - Trung tâm",
                101L, "MED-PARA-500", "Paracetamol 500mg", "Hộp", "LOT-P01",
                StockMovementType.TRANSFER_IN, 80L, day1, "TRF-2001", "Nhận chuyển kho"
        ));
        seed.add(new StockLedgerEntry(
                "MOV-004", 1, "Chi nhánh Quy Nhơn - Trung tâm",
                101L, "MED-PARA-500", "Paracetamol 500mg", "Hộp", "LOT-P01",
                StockMovementType.SALE_OUT, 45L, day2, "INV-9010", "Xuất bán"
        ));
        seed.add(new StockLedgerEntry(
                "MOV-005", 1, "Chi nhánh Quy Nhơn - Trung tâm",
                101L, "MED-PARA-500", "Paracetamol 500mg", "Hộp", "LOT-P01",
                StockMovementType.ADJUSTMENT_IN, 20L, day2.plusSeconds(1800), "ADJ-3001", "Điều chỉnh tăng"
        ));
        seed.add(new StockLedgerEntry(
                "MOV-006", 1, "Chi nhánh Quy Nhơn - Trung tâm",
                101L, "MED-PARA-500", "Paracetamol 500mg", "Hộp", "LOT-P02",
                StockMovementType.DISPOSAL_OUT, 10L, day3, "DSP-4001", "Hủy lô hư hỏng"
        ));
        seed.add(new StockLedgerEntry(
                "MOV-007", 1, "Chi nhánh Quy Nhơn - Trung tâm",
                101L, "MED-PARA-500", "Paracetamol 500mg", "Hộp", "LOT-P02",
                StockMovementType.IMPORT_PURCHASE, 500L, afterPeriod, "PO-1099", "Nhập sau kỳ"
        ));

        // Chi nhánh 1 - Amoxicillin 500mg: đầu kỳ 50, nhập 60, xuất 25, cuối kỳ 85
        seed.add(new StockLedgerEntry(
                "MOV-008", 1, "Chi nhánh Quy Nhơn - Trung tâm",
                102L, "MED-AMOX-500", "Amoxicillin 500mg", "Vỉ", "LOT-A01",
                StockMovementType.IMPORT_PURCHASE, 50L, beforePeriod, "PO-1002", "Nhập đầu kỳ"
        ));
        seed.add(new StockLedgerEntry(
                "MOV-009", 1, "Chi nhánh Quy Nhơn - Trung tâm",
                102L, "MED-AMOX-500", "Amoxicillin 500mg", "Vỉ", "LOT-A01",
                StockMovementType.IMPORT_PURCHASE, 60L, day1, "PO-1015", "Nhập bổ sung"
        ));
        seed.add(new StockLedgerEntry(
                "MOV-010", 1, "Chi nhánh Quy Nhơn - Trung tâm",
                102L, "MED-AMOX-500", "Amoxicillin 500mg", "Vỉ", "LOT-A01",
                StockMovementType.SALE_OUT, 25L, day3, "INV-9025", "Xuất bán"
        ));

        // Chi nhánh 2: dữ liệu riêng để test cô lập theo branchId
        seed.add(new StockLedgerEntry(
                "MOV-011", 2, "Chi nhánh Quy Nhơn - Ngô Mây",
                101L, "MED-PARA-500", "Paracetamol 500mg", "Hộp", "LOT-P03",
                StockMovementType.IMPORT_PURCHASE, 120L, day1, "PO-2001", "Nhập chi nhánh 2"
        ));

        this.entries = Collections.unmodifiableList(seed);
    }

    @Override
    public List<StockLedgerEntry> findAllMovements() {
        return entries;
    }
}