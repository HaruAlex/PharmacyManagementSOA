package services.reports;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.time.Instant;
import models.reports.inventory.InventoryReportItem;
import models.reports.inventory.InventoryReportQuery;
import models.reports.inventory.InventoryReportResponse;
import org.junit.Before;
import org.junit.Test;
import repositories.reports.InMemoryInventoryReportRepository;

/**
 * Unit test (JUnit 4) cho BE-99: kiểm tra Tồn đầu kỳ, Nhập, Xuất, Tồn cuối kỳ.
 */
public class InventoryReportServiceTest {

    private InventoryReportService reportService;

    @Before
    public void setUp() {
        reportService = new InventoryReportService(new InMemoryInventoryReportRepository());
    }

    @Test
    public void shouldCalculateOpeningInboundOutboundAndClosingStock() {
        InventoryReportQuery query = new InventoryReportQuery(
                1,
                101L,
                null,
                Instant.parse("2026-12-01T00:00:00Z"),
                Instant.parse("2026-12-04T23:59:59Z"),
                false
        );

        InventoryReportResponse response = reportService.generatePeriodReport(query);

        assertNotNull(response);
        assertEquals(1, response.getItems().size());

        InventoryReportItem item = response.getItems().get(0);
        assertEquals(170L, item.getOpeningStock());
        assertEquals(100L, item.getInboundStock());
        assertEquals(55L, item.getOutboundStock());
        assertEquals(215L, item.getClosingStock());
        assertEquals(item.getOpeningStock() + item.getInboundStock() - item.getOutboundStock(), item.getClosingStock());
    }

    @Test
    public void shouldSummarizeAllDrugsInBranch() {
        InventoryReportQuery query = new InventoryReportQuery(
                1,
                null,
                null,
                Instant.parse("2026-12-01T00:00:00Z"),
                Instant.parse("2026-12-04T23:59:59Z"),
                false
        );

        InventoryReportResponse response = reportService.generatePeriodReport(query);

        assertNotNull(response.getSummary());
        assertEquals(2, response.getSummary().getTotalItems());
        assertEquals(220L, response.getSummary().getTotalOpeningStock());
        assertEquals(160L, response.getSummary().getTotalInboundStock());
        assertEquals(80L, response.getSummary().getTotalOutboundStock());
        assertEquals(300L, response.getSummary().getTotalClosingStock());
    }

    @Test
    public void shouldGroupByLotWhenEnabled() {
        InventoryReportQuery query = new InventoryReportQuery(
                1,
                101L,
                null,
                Instant.parse("2026-12-01T00:00:00Z"),
                Instant.parse("2026-12-04T23:59:59Z"),
                true
        );

        InventoryReportResponse response = reportService.generatePeriodReport(query);
        assertEquals(2, response.getItems().size());
    }

    @Test
    public void shouldFilterByKeywordAndBranch() {
        InventoryReportQuery query = new InventoryReportQuery(
                2,
                null,
                "para",
                Instant.parse("2026-12-01T00:00:00Z"),
                Instant.parse("2026-12-04T23:59:59Z"),
                false
        );

        InventoryReportResponse response = reportService.generatePeriodReport(query);
        assertEquals(1, response.getItems().size());
        assertTrue(response.getItems().stream().allMatch(i -> Integer.valueOf(2).equals(i.getBranchId())));
        assertEquals(120L, response.getItems().get(0).getInboundStock());
    }

    @Test(expected = IllegalArgumentException.class)
    public void shouldThrowWhenFromDateAfterToDate() {
        InventoryReportQuery invalid = new InventoryReportQuery(
                1,
                null,
                null,
                Instant.parse("2026-12-10T00:00:00Z"),
                Instant.parse("2026-12-01T00:00:00Z"),
                false
        );

        reportService.generatePeriodReport(invalid);
    }
}