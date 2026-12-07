package controllers;

import org.junit.Before;
import org.junit.Test;
import play.mvc.Result;
import play.test.Helpers;
import repositories.ReportRepository;
import services.ReportExportService;
import services.ReportService;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class ReportControllerTest {
	private ReportRepository repository;
	private ReportController controller;

	@Before
	public void setUp() {
		repository = mock(ReportRepository.class);
		controller = new ReportController(
				repository, mock(ReportService.class), mock(ReportExportService.class));
	}

	// BE-98: test response thong ke thuoc ban chay/bán chậm.
	@Test
	public void fastDrugSalesReturnsJson() {
		when(repository.drugSales("2026-11-01", "2026-12-04", 2L, 20, "fast"))
				.thenReturn(List.of(new ReportRepository.DrugSalesRow(
						10L, "DRUG-10", "Paracetamol", BigDecimal.valueOf(100), BigDecimal.valueOf(1500000))));

		Result result = controller.drugSales("2026-11-01", "2026-12-04", 2L, "fast", 20);

		assertEquals(200, result.status());
		String body = Helpers.contentAsString(result);
		assertTrue(body.contains("Paracetamol"));
		assertTrue(body.contains("\"sort\":\"fast\""));
		verify(repository).drugSales("2026-11-01", "2026-12-04", 2L, 20, "fast");
	}

	// BE-98: sort chi chap nhan fast hoac slow.
	@Test
	public void slowDrugSalesRejectsInvalidSort() {
		Result result = controller.drugSales("2026-11-01", "2026-12-04", null, "middle", 20);

		assertEquals(400, result.status());
		String body = Helpers.contentAsString(result);
		assertTrue(body.contains("INVALID_SORT"));
	}

	@Test
	public void drugSalesRejectsReversedDateRange() {
		Result result = controller.drugSales("2026-12-04", "2026-11-01", null, "fast", 20);

		assertEquals(400, result.status());
		assertTrue(Helpers.contentAsString(result).contains("INVALID_REQUEST"));
	}

	// BE-105: test so theo doi don thuoc va thuoc kiem soat.
	@Test
	public void prescriptionJournalReturnsPrescriptionAndControlledQuantities() {
		when(repository.prescriptionJournal("2026-11-01", "2026-12-04", null, 20))
				.thenReturn(List.of(new ReportRepository.PrescriptionJournalRow(
						30L, "RX-30", 55L, "Dr. Lan", "Clinic A", "2026-12-01",
						7L, "2026-12-01T10:00", 2,
						BigDecimal.valueOf(350000), BigDecimal.valueOf(12), BigDecimal.valueOf(20))));

		Result result = controller.prescriptionJournal("2026-11-01", "2026-12-04", null, 20);

		assertEquals(200, result.status());
		String body = Helpers.contentAsString(result);
		assertTrue(body.contains("RX-30"));
		assertTrue(body.contains("controlledQuantity"));
		assertTrue(body.contains("prescriptionQuantity"));
		verify(repository).prescriptionJournal("2026-11-01", "2026-12-04", null, 20);
	}

	@Test
	public void reportRejectsLimitOutsideAllowedRange() {
		Result result = controller.drugSales("2026-11-01", "2026-12-04", null, "fast", 201);

		assertEquals(400, result.status());
		assertTrue(Helpers.contentAsString(result).contains("limit must be"));
	}
}
