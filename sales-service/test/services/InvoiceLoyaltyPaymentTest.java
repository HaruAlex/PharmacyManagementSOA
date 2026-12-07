package services;

import clients.CatalogClient;
import clients.InventoryClient;
import models.Invoice;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import repositories.InvoiceDetailLotRepository;
import repositories.InvoiceDetailRepository;
import repositories.InvoiceRepository;
import repositories.PrescriptionRepository;
import repositories.PromotionRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class InvoiceLoyaltyPaymentTest {
	private InvoiceRepository invoiceRepository;
	private InventoryClient inventoryClient;
	private InvoiceService invoiceService;

	@BeforeEach
	void setUp() {
		invoiceRepository = mock(InvoiceRepository.class);
		InvoiceDetailRepository invoiceDetailRepository = mock(InvoiceDetailRepository.class);
		InvoiceDetailLotRepository invoiceDetailLotRepository = mock(InvoiceDetailLotRepository.class);
		inventoryClient = mock(InventoryClient.class);
		invoiceService = new InvoiceService(invoiceRepository, invoiceDetailRepository,
				invoiceDetailLotRepository, inventoryClient, mock(PrescriptionRepository.class),
				mock(PromotionRepository.class), mock(CatalogClient.class));
	}

	// BE-82: a paid invoice cancellation is allowed only after Inventory restores stock; repository queues reversal atomically.
	@Test
	void paidInvoiceCancellationRestoresStockAndQueuesTheTransactionalReversal() throws Exception {
		Invoice invoice = new Invoice();
		invoice.setInvoiceId(41L);
		invoice.setBranchId(2L);
		invoice.setStatus(Invoice.InvoiceStatus.COMPLETED);
		invoice.setPaymentStatus(Invoice.PaymentStatus.PAID);
		when(invoiceRepository.findById(41L, 2L)).thenReturn(Optional.of(invoice));
		when(inventoryClient.restoreStockByInvoiceIdInternal(2L, 41L, null, "")).thenReturn(true);
		when(invoiceRepository.cancel(41L, Invoice.InvoiceStatus.COMPLETED, 2L)).thenReturn(true);

		assertTrue(invoiceService.cancelInvoice(41L, 2L, null));
		verify(inventoryClient).restoreStockByInvoiceIdInternal(2L, 41L, null, "");
		verify(invoiceRepository).cancel(41L, Invoice.InvoiceStatus.COMPLETED, 2L);
	}

	@Test
	void completedPaidInvoiceCanBeCancelledOrReturnedThroughReversalFlows() {
		Invoice invoice = new Invoice();
		invoice.setStatus(Invoice.InvoiceStatus.COMPLETED);
		invoice.setPaymentStatus(Invoice.PaymentStatus.PAID);
		when(invoiceRepository.findById(41L, 2L)).thenReturn(Optional.of(invoice));

		assertTrue(invoiceService.canCancelInvoice(41L, 2L));
		assertTrue(invoiceService.canReturnInvoice(41L, 2L));
	}
}
