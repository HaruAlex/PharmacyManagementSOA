package services.reports;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.math.BigDecimal;
import java.time.Instant;
import models.reports.transfer.StockTransferReportQuery;
import models.reports.transfer.StockTransferReportResponse;
import models.reports.transfer.TransferReportStatus;
import org.junit.Before;
import org.junit.Test;
import repositories.reports.InMemoryStockTransferReportRepository;

/**
 * Unit test (JUnit 4) cho BE-103:
 * Kiem tra tong hop phieu chuyen kho, so luong hang dang chuyen (IN_TRANSIT)
 * va so luong/gia tri chenh lech (DISCREPANCY).
 */
public class StockTransferReportServiceTest {

    private StockTransferReportService transferReportService;

    @Before
    public void setUp() {
        // Khoi tao service voi du lieu mau truoc moi test case
        transferReportService = new StockTransferReportService(new InMemoryStockTransferReportRepository());
    }

    @Test
    public void shouldSummarizeTransfersInTransitAndDiscrepancy() {
        StockTransferReportQuery query = new StockTransferReportQuery(
                null,
                null,
                null,
                null,
                null,
                null,
                false
        );

        StockTransferReportResponse response = transferReportService.generateTransferReport(query);

        assertNotNull(response);
        // Tong 4 phieu: TRF-001 (COMPLETED), TRF-002 (IN_TRANSIT 60), TRF-003 (DISCREPANCY -5 => 150,000), TRF-004 (IN_TRANSIT 20)
        assertEquals(4, response.getSummary().getTotalTransfers());
        assertEquals(2, response.getSummary().getInTransitCount());
        assertEquals(1, response.getSummary().getDiscrepancyCount());
        assertEquals(1, response.getSummary().getCompletedCount());

        // Tong hang dang chuyen: 60 + 20 = 80
        assertEquals(80L, response.getSummary().getTotalInTransitQuantity());

        // Tong chenh lech so luong: |35 - 40| = 5; gia tri chenh lech: 5 * 30,000 = 150,000.00
        assertEquals(5L, response.getSummary().getTotalDiscrepancyQuantity());
        assertEquals(0, new BigDecimal("150000.00").compareTo(response.getSummary().getTotalDiscrepancyValue()));
    }

    @Test
    public void shouldFilterInTransitTransfersOnly() {
        StockTransferReportQuery query = new StockTransferReportQuery(
                null,
                null,
                null,
                null,
                null,
                TransferReportStatus.IN_TRANSIT,
                false
        );

        StockTransferReportResponse response = transferReportService.generateTransferReport(query);

        assertEquals(2, response.getItems().size());
        assertEquals(80L, response.getSummary().getTotalInTransitQuantity());
    }

    @Test
    public void shouldFilterByBranchSourceOrTarget() {
        // Chi nhanh 3 chi xuat hien o phieu TRF-003 (1 -> 3)
        StockTransferReportQuery query = new StockTransferReportQuery(
                3,
                null,
                null,
                null,
                null,
                null,
                false
        );

        StockTransferReportResponse response = transferReportService.generateTransferReport(query);

        assertEquals(1, response.getItems().size());
        assertEquals("TRF-003", response.getItems().get(0).getTransferCode());
        assertEquals(TransferReportStatus.DISCREPANCY, response.getItems().get(0).getStatus());
    }

    @Test(expected = IllegalArgumentException.class)
    public void shouldThrowWhenFromDateAfterToDate() {
        StockTransferReportQuery invalid = new StockTransferReportQuery(
                1,
                null,
                null,
                Instant.parse("2026-12-10T00:00:00Z"),
                Instant.parse("2026-12-01T00:00:00Z"),
                null,
                false
        );

        transferReportService.generateTransferReport(invalid);
    }
}