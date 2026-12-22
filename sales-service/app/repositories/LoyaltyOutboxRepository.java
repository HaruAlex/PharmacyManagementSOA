package repositories;

import play.db.Database;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

@Singleton
public class LoyaltyOutboxRepository {
	private final Database database;

	@Inject
	public LoyaltyOutboxRepository(Database database) {
		this.database = database;
	}

	public List<Event> claimBatch(int size) {
		return database.withConnection(connection -> {
			String sql = "WITH ready AS (" +
					"SELECT TOP (?) o.OutboxId, o.EventId, o.EventType, o.CustomerId, o.InvoiceId, o.AmountPaid, o.RequestId, o.Status, o.LockedUntil " +
					"FROM sales.LoyaltyOutbox o WITH (UPDLOCK, READPAST, ROWLOCK) " +
					"WHERE ((o.Status = 'PENDING' AND o.NextAttemptAt <= SYSUTCDATETIME()) " +
					"OR (o.Status = 'PROCESSING' AND o.LockedUntil < SYSUTCDATETIME())) " +
					"AND NOT EXISTS (SELECT 1 FROM sales.LoyaltyOutbox earlier " +
					"WHERE earlier.InvoiceId = o.InvoiceId AND earlier.OutboxId < o.OutboxId " +
					"AND earlier.Status <> 'SENT') " +
					"ORDER BY o.OutboxId) " +
					"UPDATE ready SET Status = 'PROCESSING', LockedUntil = DATEADD(SECOND, 60, SYSUTCDATETIME()) " +
					"OUTPUT inserted.OutboxId, inserted.EventId, inserted.EventType, inserted.CustomerId, " +
					"inserted.InvoiceId, inserted.AmountPaid, inserted.RequestId";
			List<Event> events = new ArrayList<>();
			try (PreparedStatement statement = connection.prepareStatement(sql)) {
				statement.setInt(1, size);
				try (ResultSet rows = statement.executeQuery()) {
					while (rows.next()) {
						events.add(new Event(rows.getLong("OutboxId"), rows.getString("EventId"),
								EventType.valueOf(rows.getString("EventType")), rows.getLong("CustomerId"),
								rows.getLong("InvoiceId"), rows.getBigDecimal("AmountPaid"),
								rows.getString("RequestId")));
					}
				}
			}
			return events;
		});
	}

	public void markSent(long outboxId) {
		database.withConnection(connection -> {
			try (PreparedStatement statement = connection.prepareStatement(
					"UPDATE sales.LoyaltyOutbox SET Status = 'SENT', SentAt = SYSUTCDATETIME(), " +
							"LockedUntil = NULL, LastError = NULL WHERE OutboxId = ? AND Status = 'PROCESSING'")) {
				statement.setLong(1, outboxId);
				if (statement.executeUpdate() != 1) {
					throw new IllegalStateException("Loyalty outbox event was not marked as sent");
				}
			}
			return null;
		});
	}

	public void markFailed(long outboxId, String error) {
		database.withConnection(connection -> {
			try (PreparedStatement statement = connection.prepareStatement(
					"UPDATE sales.LoyaltyOutbox SET Status = 'FAILED', LockedUntil = NULL, LastError = ? " +
							"WHERE OutboxId = ? AND Status = 'PROCESSING'")) {
				setError(statement, error, 1);
				statement.setLong(2, outboxId);
				if (statement.executeUpdate() != 1) {
					throw new IllegalStateException("Loyalty outbox event was not marked as failed");
				}
			}
			return null;
		});
	}

	public void scheduleRetry(long outboxId, String error) {
		database.withConnection(connection -> {
			String sql = "UPDATE sales.LoyaltyOutbox SET Status = 'PENDING', Attempts = Attempts + 1, " +
					"NextAttemptAt = DATEADD(SECOND, CASE WHEN Attempts >= 8 THEN 300 " +
					"ELSE POWER(2, Attempts) END, SYSUTCDATETIME()), LockedUntil = NULL, LastError = ? " +
					"WHERE OutboxId = ? AND Status = 'PROCESSING'";
			try (PreparedStatement statement = connection.prepareStatement(sql)) {
				setError(statement, error, 1);
				statement.setLong(2, outboxId);
				if (statement.executeUpdate() != 1) {
					throw new IllegalStateException("Loyalty outbox event was not scheduled for retry");
				}
			}
			return null;
		});
	}

	private void setError(PreparedStatement statement, String error, int index) throws java.sql.SQLException {
		String safeError = error == null ? "Catalog request failed" : error;
		statement.setString(index, safeError.length() > 1000 ? safeError.substring(0, 1000) : safeError);
	}

	public enum EventType { EARN, RETURN, CANCEL }

	public static final class Event {
		public final long outboxId;
		public final String eventId;
		public final EventType eventType;
		public final long customerId;
		public final long invoiceId;
		public final BigDecimal amountPaid;
		public final String requestId;

		private Event(long outboxId, String eventId, EventType eventType, long customerId,
					  long invoiceId, BigDecimal amountPaid, String requestId) {
			this.outboxId = outboxId;
			this.eventId = eventId;
			this.eventType = eventType;
			this.customerId = customerId;
			this.invoiceId = invoiceId;
			this.amountPaid = amountPaid;
			this.requestId = requestId;
		}
	}
}
