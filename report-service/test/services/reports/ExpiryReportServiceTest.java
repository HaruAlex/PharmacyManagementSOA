package services.reports;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import models.reports.expiry.ExpiryReportItem;
import models.reports.expiry.ExpiryReportQuery;
import models.reports.expiry.ExpiryReportResponse;
import models.reports.expiry.ExpiryStatus;
import org.junit.Before;
import org.junit.Test;
import repositories.reports.InMemoryExpiryReportRepository;

/**
 * Unit test (JUnit 4) cho BE-102:
 * Kiem tra phan loai thuoc het han / can date, loai bo thuoc con han an toan,
 * tinh gia tri ton that tung lo va tong hop theo nhom.
 */
public class ExpiryReportServiceTest {

    private ExpiryReportService expiryReportService;

    @Before
    public void setUp() {
        // Khoi tao service voi du lieu mau truoc moi test case
        expiryReportService = new ExpiryReportService(new InMemoryExpiryReportRepository());
    }

    @Test
    public void shouldReturnExpiredAndNearExpiryItemsWithLossAmounts() {
        // Moc 2026-12-04, nguong can date 30 ngay: chi nhanh 1 co 1 lo het han (300,000) va 1 lo can date (250,000)
        ExpiryReportQuery query = new ExpiryReportQuery(
                1,
                null,
                null,
                LocalDate.parse("2026-12-04"),
                30,
                null
        );

        ExpiryReportResponse response = expiryReportService.generateExpiryReport(query);

        assertNotNull(response);
        assertEquals(2, response.getItems().size());
        assertEquals(1, response.getSummary().getExpiredCount());
        assertEquals(1, response.getSummary().getNearExpiryCount());
        assertEquals(0, new BigDecimal("300000.00").compareTo(response.getSummary().getExpiredLossAmount()));
        assertEquals(0, new BigDecimal("250000.00").compareTo(response.getSummary().getNearExpiryLossAmount()));
        assertEquals(0, new BigDecimal("550000.00").compareTo(response.getSummary().getTotalLossAmount()));

        ExpiryReportItem first = response.getItems().get(0);
        assertEquals(ExpiryStatus.EXPIRED, first.getStatus());
        assertTrue(first.getDaysRemaining() < 0);
    }

    @Test
    public void shouldFilterByStatusExpiredOnly() {
        ExpiryReportQuery query = new ExpiryReportQuery(
                1,
                null,
                null,
                LocalDate.parse("2026-12-04"),
                30,
                ExpiryStatus.EXPIRED
        );

        ExpiryReportResponse response = expiryReportService.generateExpiryReport(query);

        assertEquals(1, response.getItems().size());
        assertEquals(ExpiryStatus.EXPIRED, response.getItems().get(0).getStatus());
        assertEquals(0, new BigDecimal("300000.00").compareTo(response.getSummary().getTotalLossAmount()));
    }

    @Test(expected = IllegalArgumentException.class)
    public void shouldThrowWhenNearExpiryDaysIsNegative() {
        ExpiryReportQuery invalid = new ExpiryReportQuery(
                1,
                null,
                null,
                LocalDate.parse("2026-12-04"),
                -5,
                null
        );

        expiryReportService.generateExpiryReport(invalid);
    }
}