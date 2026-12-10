package services;

import clients.InventoryClient;
import clients.InventoryClientException;
import models.Invoice;
import models.SalesReturn;
import models.SalesReturnDetail;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import play.libs.Json;
import repositories.InvoiceRepository;
import repositories.SalesReturnRepository;

import java.util.Optional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class SalesReturnLoyaltyTest {
	private SalesReturnRepository repository;
	private InvoiceRepository invoiceRepository;
	private InventoryClient inventoryClient;
	private SalesReturnService service;

	@BeforeEach
	void setUp() {
		repository = mock(SalesReturnRepository.class);
		invoiceRepository = mock(InvoiceRepository.class);
		inventoryClient = mock(InventoryClient.class);
		service = new SalesReturnService(repository, invoiceRepository, inventoryClient);
	}

	// BE-82: approval delegates to one transaction that changes return state and queues its refund reversal.
	@Test
	void paidInvoiceReturnQueuesLoyaltyReversalWhenApproved() throws Exception {
		SalesReturn draft = new SalesReturn("RET-1", 41L, 7L);
		draft.setSalesReturnId(55L);
		draft.setNote("Customer return");
		when(repository.findById(55L, 2L)).thenReturn(Optional.of(draft));
		Invoice invoice = new Invoice();
		invoice.setInvoiceId(41L);
		invoice.setBranchId(2L);
		invoice.setStatus(Invoice.InvoiceStatus.COMPLETED);
		invoice.setPaymentStatus(Invoice.PaymentStatus.PAID);
		when(invoiceRepository.findById(41L, 2L)).thenReturn(Optional.of(invoice));
		SalesReturnDetail detail = new SalesReturnDetail(55L, 501L,
				new java.math.BigDecimal("1.00"), new java.math.BigDecimal("10.00"));
		when(repository.findDetailsByReturnId(55L)).thenReturn(List.of(detail));
		SalesReturn approvedReturn = new SalesReturn("RET-1", 41L, 7L);
		approvedReturn.setSalesReturnId(55L);
		approvedReturn.setStatus(SalesReturn.SalesReturnStatus.APPROVED);
		when(repository.approveWithLoyaltyReversal(55L, 2L)).thenReturn(approvedReturn);
		when(inventoryClient.processSalesReturnInternal(
				eq("RET-1"), eq(41L), eq(2L), eq(7L), eq("Customer return"),
				anyList(), isNull())).thenReturn(Json.newObject());

		SalesReturn approved = service.approveSalesReturn(55L, 2L);

		assertEquals(SalesReturn.SalesReturnStatus.APPROVED, approved.getStatus());
		verify(inventoryClient).processSalesReturnInternal(
				eq("RET-1"), eq(41L), eq(2L), eq(7L), eq("Customer return"),
				anyList(), isNull());
		verify(repository).approveWithLoyaltyReversal(55L, 2L);
	}

	@Test
	void inventoryFailureLeavesReturnUnapproved() throws Exception {
		SalesReturn draft = new SalesReturn("RET-FAIL", 41L, 7L);
		draft.setSalesReturnId(56L);
		draft.setNote("Customer return");
		when(repository.findById(56L, 2L)).thenReturn(Optional.of(draft));
		Invoice invoice = new Invoice();
		invoice.setInvoiceId(41L);
		invoice.setBranchId(2L);
		invoice.setStatus(Invoice.InvoiceStatus.COMPLETED);
		invoice.setPaymentStatus(Invoice.PaymentStatus.PAID);
		when(invoiceRepository.findById(41L, 2L)).thenReturn(Optional.of(invoice));
		when(repository.findDetailsByReturnId(56L)).thenReturn(List.of(
				new SalesReturnDetail(56L, 501L,
						new java.math.BigDecimal("1.00"), new java.math.BigDecimal("10.00"))));
		when(inventoryClient.processSalesReturnInternal(
				eq("RET-FAIL"), eq(41L), eq(2L), eq(7L), eq("Customer return"),
				anyList(), isNull())).thenThrow(new InventoryClientException(409, "conflict"));

		assertThrows(IllegalStateException.class, () -> service.approveSalesReturn(56L, 2L));

		verify(repository, never()).approveWithLoyaltyReversal(anyLong(), any());
	}

	@Test
	void anApprovedReturnCannotBeCancelledAfterItsReversalHasBeenQueued() {
		SalesReturn approved = new SalesReturn("RET-2", 42L, 7L);
		approved.setSalesReturnId(56L);
		approved.setStatus(SalesReturn.SalesReturnStatus.APPROVED);
		when(repository.findById(56L, 2L)).thenReturn(Optional.of(approved));

		org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
				() -> service.cancelSalesReturn(56L, "cancel", 2L));
		verify(repository, never()).update(any(SalesReturn.class), eq(2L));
	}

	@Test
	void draftReturnIsDeletedWithinItsBranchScope() {
		SalesReturn draft = new SalesReturn("RET-3", 43L, 7L);
		when(repository.findById(57L, 2L)).thenReturn(Optional.of(draft));
		when(repository.delete(57L, 2L)).thenReturn(true);

		assertTrue(service.deleteSalesReturn(57L, 2L));
		verify(repository).delete(57L, 2L);
	}

	@Test
	void missingReturnIsNotDeleted() {
		when(repository.findById(58L, 2L)).thenReturn(Optional.empty());

		assertFalse(service.deleteSalesReturn(58L, 2L));
		verify(repository, never()).delete(anyLong(), any());
	}

	@Test
	void approvedReturnCannotBeDeleted() {
		SalesReturn approved = new SalesReturn("RET-4", 44L, 7L);
		approved.setStatus(SalesReturn.SalesReturnStatus.APPROVED);
		when(repository.findById(59L, 2L)).thenReturn(Optional.of(approved));

		assertThrows(IllegalStateException.class, () -> service.deleteSalesReturn(59L, 2L));
		verify(repository, never()).delete(anyLong(), any());
	}

	@Test
	void createReturnRejectsInvoiceThatIsNotCompleted() {
		Invoice invoice = new Invoice();
		invoice.setInvoiceId(60L);
		invoice.setStatus(Invoice.InvoiceStatus.DRAFT);
		when(invoiceRepository.findById(60L, 2L)).thenReturn(Optional.of(invoice));

		SalesReturn draft = new SalesReturn("RET-5", 60L, 7L);
		draft.setDetails(List.of(new SalesReturnDetail()));

		assertThrows(IllegalArgumentException.class, () -> service.createSalesReturn(draft, 2L));
		verify(repository, never()).create(any(SalesReturn.class));
	}

	@Test
	void returnCountUsesTheRequestedBranchScope() {
		when(repository.getCountByInvoiceId(61L, 2L)).thenReturn(3);

		assertEquals(3, service.getSalesReturnCountByInvoiceId(61L, 2L));
		verify(repository).getCountByInvoiceId(61L, 2L);
	}

	@Test
	void returnCountRejectsInvalidInvoiceId() {
		assertThrows(IllegalArgumentException.class, () -> service.getSalesReturnCountByInvoiceId(0L, 2L));
		verifyNoInteractions(repository);
	}
}
