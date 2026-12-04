package repositories;

import models.Customer;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class LoyaltyPointsRepositoryTest extends CatalogTestSupport {
	@Test
	public void awardsFloorPointsAtThousandVndBoundaries() {
		Customer customer = createCustomer("LOYALTY-BOUNDARY");
		LoyaltyPointsRepository repository = app.injector().instanceOf(LoyaltyPointsRepository.class);

		LoyaltyPointsRepository.AwardResult below = repository.earn(customer.getId(), 81001, java.math.BigDecimal.valueOf(999));
		LoyaltyPointsRepository.AwardResult threshold = repository.earn(customer.getId(), 81002, java.math.BigDecimal.valueOf(1000));
		LoyaltyPointsRepository.AwardResult above = repository.earn(customer.getId(), 81003, java.math.BigDecimal.valueOf(1999));
		LoyaltyPointsRepository.AwardResult twoThresholds = repository.earn(
				customer.getId(), 81004, java.math.BigDecimal.valueOf(2000));

		assertEquals(0, below.pointsEarned);
		assertEquals(1, threshold.pointsEarned);
		assertEquals(1, above.pointsEarned);
		assertEquals(2, twoThresholds.pointsEarned);
		assertEquals(4, app.injector().instanceOf(CustomerRepository.class)
				.findById(customer.getId()).orElseThrow().getLoyaltyPoints().intValue());
	}

	@Test
	public void repeatedInvoiceReturnsTheOriginalLedgerResultWithoutAddingAgain() {
		Customer customer = createCustomer("LOYALTY-RETRY");
		LoyaltyPointsRepository repository = app.injector().instanceOf(LoyaltyPointsRepository.class);

		LoyaltyPointsRepository.AwardResult first = repository.earn(
				customer.getId(), 82001, java.math.BigDecimal.valueOf(25999));
		LoyaltyPointsRepository.AwardResult retry = repository.earn(
				customer.getId(), 82001, java.math.BigDecimal.valueOf(25999));

		assertEquals(25, first.pointsEarned);
		assertFalse(first.replayed);
		assertTrue(retry.replayed);
		assertEquals(25, retry.balance);
		assertEquals(25, app.injector().instanceOf(CustomerRepository.class)
				.findById(customer.getId()).orElseThrow().getLoyaltyPoints().intValue());
	}

	@Test
	public void partialRefundsReverseCumulativePointsAndCancellationReversesTheRemainderOnce() {
		Customer customer = createCustomer("LOYALTY-REVERSAL");
		LoyaltyPointsRepository repository = app.injector().instanceOf(LoyaltyPointsRepository.class);
		repository.earn(customer.getId(), 84001, java.math.BigDecimal.valueOf(25999));

		LoyaltyPointsRepository.AwardResult firstReturn = repository.reverse(customer.getId(), 84001,
				"R:84001:1", LoyaltyPointsRepository.TransactionType.RETURN,
				java.math.BigDecimal.valueOf(1000));
		LoyaltyPointsRepository.AwardResult secondReturn = repository.reverse(customer.getId(), 84001,
				"R:84001:2", LoyaltyPointsRepository.TransactionType.RETURN,
				java.math.BigDecimal.valueOf(1000));
		LoyaltyPointsRepository.AwardResult cancellation = repository.reverse(customer.getId(), 84001,
				"C:84001", LoyaltyPointsRepository.TransactionType.CANCEL,
				java.math.BigDecimal.valueOf(25999));
		LoyaltyPointsRepository.AwardResult cancellationRetry = repository.reverse(customer.getId(), 84001,
				"C:84001", LoyaltyPointsRepository.TransactionType.CANCEL,
				java.math.BigDecimal.valueOf(25999));

		assertEquals(-1, firstReturn.pointsEarned);
		assertEquals(-1, secondReturn.pointsEarned);
		assertEquals(-23, cancellation.pointsEarned);
		assertTrue(cancellationRetry.replayed);
		assertEquals(0, cancellationRetry.balance);
		assertEquals(0, app.injector().instanceOf(CustomerRepository.class)
				.findById(customer.getId()).orElseThrow().getLoyaltyPoints().intValue());
		assertEquals(4, scalarLong("SELECT COUNT(*) FROM catalog.LoyaltyPointLedger WHERE InvoiceId = 84001"));
	}

	@Test
	public void cumulativeRefundCannotExceedTheEarnedInvoiceAmount() {
		Customer customer = createCustomer("LOYALTY-REFUND-LIMIT");
		LoyaltyPointsRepository repository = app.injector().instanceOf(LoyaltyPointsRepository.class);
		repository.earn(customer.getId(), 85001, java.math.BigDecimal.valueOf(25999));
		repository.reverse(customer.getId(), 85001, "R:85001:1",
				LoyaltyPointsRepository.TransactionType.RETURN, java.math.BigDecimal.valueOf(20000));

		try {
			repository.reverse(customer.getId(), 85001, "R:85001:2",
					LoyaltyPointsRepository.TransactionType.RETURN, java.math.BigDecimal.valueOf(6000));
			fail("Expected cumulative refund limit conflict");
		} catch (ConflictException expected) {
			assertEquals("Cumulative refunds cannot exceed the invoice amount", expected.getMessage());
		}
		assertEquals(5, app.injector().instanceOf(CustomerRepository.class)
				.findById(customer.getId()).orElseThrow().getLoyaltyPoints().intValue());
		assertEquals(2, scalarLong("SELECT COUNT(*) FROM catalog.LoyaltyPointLedger WHERE InvoiceId = 85001"));
	}

	@Test
	public void sameInvoiceWithDifferentAmountConflicts() {
		Customer customer = createCustomer("LOYALTY-CONFLICT");
		LoyaltyPointsRepository repository = app.injector().instanceOf(LoyaltyPointsRepository.class);
		repository.earn(customer.getId(), 83001, java.math.BigDecimal.valueOf(1000));

		try {
			repository.earn(customer.getId(), 83001, java.math.BigDecimal.valueOf(2000));
			fail("Expected invoice amount conflict");
		} catch (ConflictException expected) {
			assertEquals("Invoice already has a different loyalty award", expected.getMessage());
		}
		assertEquals(1, app.injector().instanceOf(CustomerRepository.class)
				.findById(customer.getId()).orElseThrow().getLoyaltyPoints().intValue());
	}

	private Customer createCustomer(String suffix) {
		Customer customer = new Customer();
		customer.setCode("C-" + suffix);
		customer.setName("Customer " + suffix);
		customer.setPhone("09" + suffix.hashCode());
		customer.setLoyaltyPoints(0);
		return app.injector().instanceOf(CustomerRepository.class).create(customer);
	}
}
