package services;

import clients.InventoryClient;
import models.Invoice;
import models.SalesReturn;
import models.SalesReturnDetail;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
	void paidInvoiceReturnQueuesLoyaltyReversalWhenApproved() {
		SalesReturn draft = new SalesReturn("RET-1", 41L, 7L);
		draft.setSalesReturnId(55L);
		when(repository.findById(55L, 2L)).thenReturn(Optional.of(draft));
		SalesReturn approvedReturn = new SalesReturn("RET-1", 41L, 7L);
		approvedReturn.setSalesReturnId(55L);
		approvedReturn.setStatus(SalesReturn.SalesReturnStatus.APPROVED);
		when(repository.approveWithLoyaltyReversal(55L, 2L)).thenReturn(approvedReturn);
		when(repository.findDetailsByReturnId(55L)).thenReturn(java.util.List.of());

		SalesReturn approved = service.approveSalesReturn(55L, 2L);

		assertEquals(SalesReturn.SalesReturnStatus.APPROVED, approved.getStatus());
		verify(repository).approveWithLoyaltyReversal(55L, 2L);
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
