package repositories.reports;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.inject.Singleton;
import models.reports.expiry.DrugBatchStock;

/**
 * Nguon du lieu mau trong bo nho (seed theo moc ngay 2026-12-04) de kiem thu logic BE-102.
 */
@Singleton
public class InMemoryExpiryReportRepository implements ExpiryReportRepository {

    private final List<DrugBatchStock> batches;

    public InMemoryExpiryReportRepository() {
        List<DrugBatchStock> seed = new ArrayList<>();

        // 1. Het han: 20 hop * 15,000 = 300,000
        seed.add(new DrugBatchStock(
                "BATCH-01", 1, "Chi nhanh Quy Nhon - Trung tam",
                101L, "MED-PARA-500", "Paracetamol 500mg", "Hop", "LOT-EXP-01",
                LocalDate.parse("2026-11-15"), 20L, new BigDecimal("15000.00")
        ));

        // 2. Can date (con 11 ngay so voi 2026-12-04): 10 vi * 25,000 = 250,000
        seed.add(new DrugBatchStock(
                "BATCH-02", 1, "Chi nhanh Quy Nhon - Trung tam",
                102L, "MED-AMOX-500", "Amoxicillin 500mg", "Vi", "LOT-NEAR-02",
                LocalDate.parse("2026-12-15"), 10L, new BigDecimal("25000.00")
        ));

        // 3. Con han an toan (con 150 ngay): khong nam trong danh sach het han / can date
        seed.add(new DrugBatchStock(
                "BATCH-03", 1, "Chi nhanh Quy Nhon - Trung tam",
                103L, "MED-VITC-1000", "Vitamin C 1000mg", "Lo", "LOT-SAFE-03",
                LocalDate.parse("2027-05-03"), 50L, new BigDecimal("40000.00")
        ));

        // 4. Het han o chi nhanh 2: 5 chai * 60,000 = 300,000
        seed.add(new DrugBatchStock(
                "BATCH-04", 2, "Chi nhanh Quy Nhon - Ngo May",
                104L, "MED-CEF-250", "Cefuroxime 250mg", "Chai", "LOT-EXP-04",
                LocalDate.parse("2026-10-01"), 5L, new BigDecimal("60000.00")
        ));

        this.batches = Collections.unmodifiableList(seed);
    }

    @Override
    public List<DrugBatchStock> findAllBatches() {
        return batches;
    }
}