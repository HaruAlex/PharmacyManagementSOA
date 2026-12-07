package services;

import org.junit.Test;

import java.time.LocalDate;

import static org.junit.Assert.assertEquals;

public class ReportServiceTest {
    @Test
    public void parsesInclusiveDateRange() {
        LocalDate[] range = ReportService.dateRange("2026-12-01", "2026-12-04");

        assertEquals(LocalDate.of(2026, 12, 1), range[0]);
        assertEquals(LocalDate.of(2026, 12, 4), range[1]);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsReversedDateRange() {
        ReportService.dateRange("2026-12-05", "2026-12-04");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNonIsoDate() {
        ReportService.dateRange("04/12/2026", "2026-12-05");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsUnsupportedProfitGroupingBeforeDatabaseAccess() {
        new ReportService(null).profit("2026-12-01", "2026-12-04", null, "invalid");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsUnsupportedRevenueGroupingBeforeDatabaseAccess() {
        new ReportService(null).revenue("2026-12-01", "2026-12-04", null, "invalid", null);
    }
}