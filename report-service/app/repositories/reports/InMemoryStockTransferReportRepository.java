package repositories.reports;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.inject.Singleton;
import models.reports.transfer.StockTransferRecord;

/**
 * Du lieu mau trong bo nho gom du 3 nhom trang thai:
 * - COMPLETED: phieu chuyen khop so luong
 * - IN_TRANSIT: phieu dang tren duong chuyen
 * - DISCREPANCY: phieu co chenh lech thuc nhan so voi so xuat
 */
@Singleton
public class InMemoryStockTransferReportRepository implements StockTransferReportRepository {

    private final List<StockTransferRecord> records;

    public InMemoryStockTransferReportRepository() {
        List<StockTransferRecord> seed = new ArrayList<>();

        Instant t1 = Instant.parse("2026-12-01T08:30:00Z");
        Instant t2 = Instant.parse("2026-12-02T10:15:00Z");
        Instant t3 = Instant.parse("2026-12-03T15:00:00Z");
        Instant t4 = Instant.parse("2026-12-04T09:00:00Z");

        // Phieu 1 (TRF-001): Chi nhanh 1 -> 2, xuat 100, nhan 100 => COMPLETED, chenh lech 0
        seed.add(new StockTransferRecord(
                "TR-01", "TRF-001",
                1, "Chi nhanh Quy Nhon - Trung tam",
                2, "Chi nhanh Quy Nhon - Ngo May",
                101L, "MED-PARA-500", "Paracetamol 500mg", "Hop", "LOT-P01",
                100L, 100L, new BigDecimal("15000.00"),
                t1, t1.plusSeconds(7200), "Chuyen du so luong"
        ));

        // Phieu 2 (TRF-002): Chi nhanh 1 -> 2, xuat 60, nhan 0 (chua nhan) => IN_TRANSIT, dang chuyen 60
        seed.add(new StockTransferRecord(
                "TR-02", "TRF-002",
                1, "Chi nhanh Quy Nhon - Trung tam",
                2, "Chi nhanh Quy Nhon - Ngo May",
                102L, "MED-AMOX-500", "Amoxicillin 500mg", "Vi", "LOT-A01",
                60L, 0L, new BigDecimal("25000.00"),
                t2, null, "Dang van chuyen giua kho"
        ));

        // Phieu 3 (TRF-003): Chi nhanh 1 -> 3, xuat 40, nhan 35 => DISCREPANCY (thieu 5 hop * 30,000 = 150,000)
        seed.add(new StockTransferRecord(
                "TR-03", "TRF-003",
                1, "Chi nhanh Quy Nhon - Trung tam",
                3, "Chi nhanh An Nhon",
                103L, "MED-AUG-625", "Augmentin 625mg", "Hop", "LOT-G03",
                40L, 35L, new BigDecimal("30000.00"),
                t3, t3.plusSeconds(10800), "Thieu 5 hop khi kiem nhan"
        ));

        // Phieu 4 (TRF-004): Chi nhanh 2 -> 1, xuat 20, nhan 0 => IN_TRANSIT, dang chuyen 20
        seed.add(new StockTransferRecord(
                "TR-04", "TRF-004",
                2, "Chi nhanh Quy Nhon - Ngo May",
                1, "Chi nhanh Quy Nhon - Trung tam",
                104L, "MED-CEF-250", "Cefuroxime 250mg", "Chai", "LOT-C04",
                20L, 0L, new BigDecimal("50000.00"),
                t4, null, "Dieu chuyen hang ve kho trung tam"
        ));

        this.records = Collections.unmodifiableList(seed);
    }

    @Override
    public List<StockTransferRecord> findAllTransfers() {
        return records;
    }
}