package repositories;

import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

@Singleton
public class LoyaltyPointsRepository extends CatalogRepositorySupport {
	@Inject
	public LoyaltyPointsRepository(Database db) {
		super(db);
	}

	public AwardResult earn(long customerId, long invoiceId, BigDecimal amountPaid) {
		if (customerId <= 0 || invoiceId <= 0 || amountPaid == null || amountPaid.signum() < 0) {
			throw new IllegalArgumentException("customerId, invoiceId, and non-negative amountPaid are required");
		}
		int points = amountPaid.divideToIntegralValue(BigDecimal.valueOf(1000))
				.setScale(0, RoundingMode.DOWN).intValueExact();

		try (Connection connection = db.getConnection()) {
			connection.setAutoCommit(false);
			connection.setTransactionIsolation(Connection.TRANSACTION_SERIALIZABLE);
			try {
				AwardResult prior = findByInvoice(connection, invoiceId);
				if (prior != null) {
					if (prior.customerId != customerId || prior.amountPaid.compareTo(amountPaid) != 0) {
						throw new ConflictException("Invoice already has a different loyalty award");
					}
					connection.commit();
					return new AwardResult(customerId, invoiceId, amountPaid, prior.pointsEarned,
							prior.balance, true);
				}

				int balance;
				try (PreparedStatement customer = connection.prepareStatement(
						"SELECT LoyaltyPoints FROM catalog.Customers WHERE CustomerId = ? AND IsActive = 1")) {
					customer.setLong(1, customerId);
					try (ResultSet row = customer.executeQuery()) {
						if (!row.next()) throw new IllegalArgumentException("Active customer not found");
						balance = row.getInt(1);
					}
				}
				int nextBalance = Math.addExact(balance, points);
				try (PreparedStatement update = connection.prepareStatement(
						"UPDATE catalog.Customers SET LoyaltyPoints = ? WHERE CustomerId = ? AND IsActive = 1")) {
					update.setInt(1, nextBalance);
					update.setLong(2, customerId);
					if (update.executeUpdate() != 1) throw new IllegalStateException("Customer balance was not updated");
				}
				try (PreparedStatement insert = connection.prepareStatement(
						"INSERT INTO catalog.LoyaltyPointLedger " +
								"(EventId, TransactionType, CustomerId, InvoiceId, AmountPaid, PointsDelta, BalanceAfter) " +
								"VALUES (?, 'EARN', ?, ?, ?, ?, ?)")) {
					insert.setString(1, "E:" + invoiceId);
					insert.setLong(2, customerId);
					insert.setLong(3, invoiceId);
					insert.setBigDecimal(4, amountPaid);
					insert.setInt(5, points);
					insert.setInt(6, nextBalance);
					insert.executeUpdate();
				}
				connection.commit();
				return new AwardResult(customerId, invoiceId, amountPaid, points, nextBalance, false);
			} catch (Exception e) {
				connection.rollback();
				if (e instanceof SQLException sqlException
						&& (sqlException.getErrorCode() == 2601 || sqlException.getErrorCode() == 2627)) {
					AwardResult prior = findByInvoice(invoiceId);
					if (prior != null && prior.customerId == customerId
							&& prior.amountPaid.compareTo(amountPaid) == 0) {
						return new AwardResult(customerId, invoiceId, amountPaid, prior.pointsEarned,
								prior.balance, true);
					}
					throw new ConflictException("Invoice already has a different loyalty award");
				}
				if (e instanceof RuntimeException runtimeException) throw runtimeException;
				throw new IllegalStateException("Could not apply loyalty points", e);
			}
		} catch (SQLException e) {
			throw new IllegalStateException("Could not apply loyalty points", e);
		}
	}

	public AwardResult reverse(long customerId, long invoiceId, String eventId,
							   TransactionType transactionType, BigDecimal refundAmount) {
		if (customerId <= 0 || invoiceId <= 0 || eventId == null || eventId.isBlank()
				|| transactionType == null || transactionType == TransactionType.EARN
				|| refundAmount == null || refundAmount.signum() < 0) {
			throw new IllegalArgumentException("Valid customer, invoice, reversal event, and non-negative refundAmount are required");
		}
		try (Connection connection = db.getConnection()) {
			connection.setAutoCommit(false);
			connection.setTransactionIsolation(Connection.TRANSACTION_SERIALIZABLE);
			try {
				AwardResult event = findByEvent(connection, eventId);
				if (event != null) {
					if (event.customerId != customerId || event.invoiceId != invoiceId
							|| event.transactionType != transactionType
							|| event.amountPaid.compareTo(refundAmount) != 0) {
						throw new ConflictException("Loyalty event ID already exists with different data");
					}
					connection.commit();
					return event.asReplay();
				}

				AwardResult earn = findByEvent(connection, "E:" + invoiceId);
				if (earn == null || earn.customerId != customerId) {
					throw new ConflictException("Invoice loyalty earning was not found for this customer");
				}
				int alreadyReversed = sumReversedPoints(connection, invoiceId);
				BigDecimal alreadyRefunded = sumRefunds(connection, invoiceId);
				if (transactionType == TransactionType.RETURN
						&& alreadyRefunded.add(refundAmount).compareTo(earn.amountPaid) > 0) {
					throw new ConflictException("Cumulative refunds cannot exceed the invoice amount");
				}
				if (transactionType == TransactionType.CANCEL
						&& refundAmount.compareTo(earn.amountPaid) != 0) {
					throw new ConflictException("Cancellation amount must match the original invoice amount");
				}
				try (PreparedStatement cancelled = connection.prepareStatement(
						"SELECT 1 FROM catalog.LoyaltyPointLedger WHERE InvoiceId = ? AND TransactionType = 'CANCEL'")) {
					cancelled.setLong(1, invoiceId);
					try (ResultSet row = cancelled.executeQuery()) {
						if (row.next()) throw new ConflictException("Invoice loyalty points have already been cancelled");
					}
				}
				int desiredReversed;
				if (transactionType == TransactionType.CANCEL) {
					desiredReversed = earn.pointsEarned;
				} else {
					BigDecimal cumulativeRefund = alreadyRefunded.add(refundAmount);
					desiredReversed = cumulativeRefund.divideToIntegralValue(BigDecimal.valueOf(1000))
							.intValueExact();
					desiredReversed = Math.min(earn.pointsEarned, desiredReversed);
				}
				int pointsToReverse = Math.max(0, desiredReversed - alreadyReversed);
				int balance;
				try (PreparedStatement customer = connection.prepareStatement(
						"SELECT LoyaltyPoints FROM catalog.Customers WITH (UPDLOCK, ROWLOCK) " +
								"WHERE CustomerId = ? AND IsActive = 1")) {
					customer.setLong(1, customerId);
					try (ResultSet row = customer.executeQuery()) {
						if (!row.next()) throw new IllegalArgumentException("Active customer not found");
						balance = row.getInt(1);
					}
				}
				if (balance < pointsToReverse) {
					throw new ConflictException("Loyalty balance is insufficient for the required reversal");
				}
				int nextBalance = balance - pointsToReverse;
				try (PreparedStatement update = connection.prepareStatement(
						"UPDATE catalog.Customers SET LoyaltyPoints = ? WHERE CustomerId = ? AND IsActive = 1")) {
					update.setInt(1, nextBalance);
					update.setLong(2, customerId);
					if (update.executeUpdate() != 1) throw new IllegalStateException("Customer balance was not updated");
				}
				try (PreparedStatement insert = connection.prepareStatement(
						"INSERT INTO catalog.LoyaltyPointLedger " +
								"(EventId, TransactionType, CustomerId, InvoiceId, AmountPaid, PointsDelta, BalanceAfter) " +
								"VALUES (?, ?, ?, ?, ?, ?, ?)")) {
					insert.setString(1, eventId);
					insert.setString(2, transactionType.name());
					insert.setLong(3, customerId);
					insert.setLong(4, invoiceId);
					insert.setBigDecimal(5, refundAmount);
					insert.setInt(6, -pointsToReverse);
					insert.setInt(7, nextBalance);
					insert.executeUpdate();
				}
				connection.commit();
				return new AwardResult(customerId, invoiceId, refundAmount, -pointsToReverse,
						nextBalance, false, transactionType);
			} catch (Exception e) {
				connection.rollback();
				if (e instanceof RuntimeException runtimeException) throw runtimeException;
				throw new IllegalStateException("Could not reverse loyalty points", e);
			}
		} catch (SQLException e) {
			throw new IllegalStateException("Could not reverse loyalty points", e);
		}
	}

	private int sumReversedPoints(Connection connection, long invoiceId) throws SQLException {
		try (PreparedStatement statement = connection.prepareStatement(
				"SELECT COALESCE(-SUM(CASE WHEN PointsDelta < 0 THEN PointsDelta ELSE 0 END), 0) " +
						"FROM catalog.LoyaltyPointLedger WHERE InvoiceId = ?")) {
			statement.setLong(1, invoiceId);
			try (ResultSet row = statement.executeQuery()) { row.next(); return row.getInt(1); }
		}
	}

	private BigDecimal sumRefunds(Connection connection, long invoiceId) throws SQLException {
		try (PreparedStatement statement = connection.prepareStatement(
				"SELECT COALESCE(SUM(CASE WHEN TransactionType = 'RETURN' THEN AmountPaid ELSE 0 END), 0) " +
						"FROM catalog.LoyaltyPointLedger WHERE InvoiceId = ?")) {
			statement.setLong(1, invoiceId);
			try (ResultSet row = statement.executeQuery()) { row.next(); return row.getBigDecimal(1); }
		}
	}

	private AwardResult findByEvent(Connection connection, String eventId) throws SQLException {
		try (PreparedStatement statement = connection.prepareStatement(
				"SELECT CustomerId, InvoiceId, AmountPaid, PointsDelta, BalanceAfter, TransactionType " +
						"FROM catalog.LoyaltyPointLedger WHERE EventId = ?")) {
			statement.setString(1, eventId);
			try (ResultSet row = statement.executeQuery()) {
				if (!row.next()) return null;
				return new AwardResult(row.getLong("CustomerId"), row.getLong("InvoiceId"),
						row.getBigDecimal("AmountPaid"), row.getInt("PointsDelta"),
						row.getInt("BalanceAfter"), true,
						TransactionType.valueOf(row.getString("TransactionType")));
			}
		}
	}

	private AwardResult findByInvoice(long invoiceId) {
		try (Connection connection = db.getConnection()) {
			return findByInvoice(connection, invoiceId);
		} catch (SQLException e) {
			throw new IllegalStateException("Could not load loyalty ledger entry", e);
		}
	}

	private AwardResult findByInvoice(Connection connection, long invoiceId) throws SQLException {
		return findByEvent(connection, "E:" + invoiceId);
	}

	public enum TransactionType { EARN, RETURN, CANCEL }

	public static final class AwardResult {
		public final long customerId;
		public final long invoiceId;
		public final BigDecimal amountPaid;
		public final int pointsEarned;
		public final int balance;
		public final boolean replayed;
		public final TransactionType transactionType;

		private AwardResult(long customerId, long invoiceId, BigDecimal amountPaid,
							int pointsEarned, int balance, boolean replayed) {
			this(customerId, invoiceId, amountPaid, pointsEarned, balance, replayed, TransactionType.EARN);
		}

		private AwardResult(long customerId, long invoiceId, BigDecimal amountPaid,
							int pointsEarned, int balance, boolean replayed, TransactionType transactionType) {
			this.customerId = customerId;
			this.invoiceId = invoiceId;
			this.amountPaid = amountPaid;
			this.pointsEarned = pointsEarned;
			this.balance = balance;
			this.replayed = replayed;
			this.transactionType = transactionType;
		}

		private AwardResult asReplay() {
			return new AwardResult(customerId, invoiceId, amountPaid, pointsEarned, balance, true, transactionType);
		}
	}
}
