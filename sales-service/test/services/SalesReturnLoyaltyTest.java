package services;

import models.SalesReturn;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import repositories.SalesReturnRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class SalesReturnLoyaltyTest {
	private SalesReturnRepository repository;
	private SalesReturnService service;

	@BeforeEach
	void setUp() {
		repository = mock(SalesReturnRepository.class);
		service = new SalesReturnService(repository);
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
}
