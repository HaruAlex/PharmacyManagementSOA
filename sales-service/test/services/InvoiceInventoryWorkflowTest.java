package services;

import clients.CatalogClient;
import clients.InventoryClient;
import clients.InventoryClientException;
import models.Invoice;
import models.InvoiceDetail;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import play.mvc.Http;
import play.test.Helpers;
import repositories.InvoiceDetailLotRepository;
import repositories.InvoiceDetailRepository;
import repositories.InvoiceRepository;
import repositories.PrescriptionRepository;
import repositories.PromotionRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class InvoiceInventoryWorkflowTest {
	private static final long INVOICE_ID = 10L;
	private static final long BRANCH_ID = 2L;
	private static final long USER_ID = 7L;

	private InvoiceRepository invoiceRepository;
	private InvoiceDetailRepository invoiceDetailRepository;
	private InvoiceDetailLotRepository invoiceDetailLotRepository;
	private InventoryClient inventoryClient;
	private CatalogClient catalogClient;
	private InvoiceService invoiceService;

	@BeforeEach
	void setUp() throws Exception {
		invoiceRepository = mock(InvoiceRepository.class);
		invoiceDetailRepository = mock(InvoiceDetailRepository.class);
		invoiceDetailLotRepository = mock(InvoiceDetailLotRepository.class);
		inventoryClient = mock(InventoryClient.class);
		catalogClient = mock(CatalogClient.class);
		invoiceService = new InvoiceService(invoiceRepository, invoiceDetailRepository,
				invoiceDetailLotRepository, inventoryClient, mock(PrescriptionRepository.class),
				mock(PromotionRepository.class), catalogClient);

		Invoice invoice = new Invoice();
		invoice.setInvoiceId(INVOICE_ID);
		invoice.setBranchId(BRANCH_ID);
		invoice.setUserId(USER_ID);
		invoice.setStatus(Invoice.InvoiceStatus.DRAFT);
		when(invoiceRepository.findById(INVOICE_ID, BRANCH_ID)).thenReturn(Optional.of(invoice));

		InvoiceDetail detail = new InvoiceDetail();
		detail.setInvoiceDetailId(11L);
		detail.setInvoiceId(INVOICE_ID);
		detail.setDrugId(3L);
		detail.setQuantityBase(BigDecimal.ONE);
		when(invoiceDetailRepository.findByInvoiceId(INVOICE_ID)).thenReturn(List.of(detail));
		when(catalogClient.getDrug(eq(3L), eq(BRANCH_ID), any(Http.RequestHeader.class)))
				.thenReturn(new CatalogClient.DrugInfo(3L, "Sample", false, false));
		when(invoiceRepository.beginProcessing(INVOICE_ID, BRANCH_ID, null)).thenReturn(true);
		when(invoiceRepository.markInventoryAttempt(INVOICE_ID)).thenReturn(true);
	}

	@Test
	void uncertainInventoryResultLeavesInvoiceProcessingAndRequiresReconciliation() throws Exception {
		when(inventoryClient.deductInvoiceStockInternal(
				eq(INVOICE_ID), eq(BRANCH_ID), eq(USER_ID), anyList(), anyString()))
				.thenThrow(new InventoryClientException(503, "Inventory unavailable"));

		assertThrows(InventoryClientException.class,
				() -> invoiceService.deductInvoiceStock(INVOICE_ID, BRANCH_ID, request(), null));

		verify(invoiceRepository).markInventoryError(eq(INVOICE_ID), anyString());
		verify(invoiceRepository, never()).cancel(INVOICE_ID, Invoice.InvoiceStatus.PROCESSING, BRANCH_ID);
		verify(invoiceRepository, never()).completeProcessing(eq(INVOICE_ID), eq(BRANCH_ID), any());
	}

	@Test
	void workerSkipsAnInvoiceItCouldNotClaim() {
		Invoice invoice = new Invoice();
		invoice.setInvoiceId(INVOICE_ID);
		invoice.setBranchId(BRANCH_ID);
		invoice.setUserId(USER_ID);
		invoice.setStatus(Invoice.InvoiceStatus.PROCESSING);
		when(invoiceRepository.findStaleProcessing(5, 30, 12)).thenReturn(List.of(invoice));
		when(invoiceRepository.claimInventoryAttempt(INVOICE_ID, 30, 12)).thenReturn(false);

		invoiceService.reconcileProcessingInvoices(5, 30, 12);

		verify(invoiceRepository).claimInventoryAttempt(INVOICE_ID, 30, 12);
		verifyNoInteractions(inventoryClient);
	}

	@Test
	void definitiveOutOfStockResultCancelsInvoiceWithoutCreatingACompletion() throws Exception {
		when(inventoryClient.deductInvoiceStockInternal(
				eq(INVOICE_ID), eq(BRANCH_ID), eq(USER_ID), anyList(), anyString()))
				.thenThrow(new InventoryClientException(409, "{\"code\":\"OUT_OF_STOCK\"}"));
		when(invoiceRepository.cancel(INVOICE_ID, Invoice.InvoiceStatus.PROCESSING, BRANCH_ID))
				.thenReturn(true);

		assertThrows(InventoryClientException.class,
				() -> invoiceService.deductInvoiceStock(INVOICE_ID, BRANCH_ID, request(), null));

		verify(invoiceRepository).cancel(INVOICE_ID, Invoice.InvoiceStatus.PROCESSING, BRANCH_ID);
		verify(invoiceRepository, never()).completeProcessing(eq(INVOICE_ID), eq(BRANCH_ID), any());
	}

	private Http.Request request() {
		return Helpers.fakeRequest("POST", "/api/sales/invoices/10/complete")
				.header("X-Request-Id", "req-invoice-10")
				.build();
	}
}
