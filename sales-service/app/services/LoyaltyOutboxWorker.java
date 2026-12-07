package services;

import clients.LoyaltyCatalogClient;
import play.Logger;
import repositories.LoyaltyOutboxRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Singleton
public final class LoyaltyOutboxWorker implements AutoCloseable {
	private final LoyaltyOutboxRepository repository;
	private final LoyaltyCatalogClient catalogClient;
	private final ScheduledExecutorService executor;

	@Inject
	public LoyaltyOutboxWorker(LoyaltyOutboxRepository repository, LoyaltyCatalogClient catalogClient) {
		this.repository = repository;
		this.catalogClient = catalogClient;
		this.executor = Executors.newSingleThreadScheduledExecutor(task -> {
			Thread thread = new Thread(task, "sales-loyalty-outbox");
			thread.setDaemon(true);
			return thread;
		});
		this.executor.scheduleWithFixedDelay(this::dispatchBatch, 5, 5, TimeUnit.SECONDS);
	}

	private void dispatchBatch() {
		try {
			for (LoyaltyOutboxRepository.Event event : repository.claimBatch(10)) {
				try {
					catalogClient.earn(event);
					repository.markSent(event.outboxId);
				} catch (LoyaltyCatalogClient.UpstreamException e) {
					if (e.getStatusCode() >= 400 && e.getStatusCode() < 500 && e.getStatusCode() != 429) {
						Logger.error("Loyalty outbox event " + event.eventId +
									" failed permanently with Catalog HTTP " + e.getStatusCode(), e);
						repository.markFailed(event.outboxId, e.getMessage());
					} else {
					Logger.error("Loyalty outbox event " + event.outboxId + " will be retried", e);
						repository.scheduleRetry(event.outboxId, e.getMessage());
					}
				} catch (Exception e) {
					Logger.error("Loyalty outbox event " + event.outboxId + " will be retried", e);
					repository.scheduleRetry(event.outboxId, e.getMessage());
				}
			}
		} catch (Exception e) {
			Logger.error("Could not read the Sales loyalty outbox", e);
		}
	}

	@Override
	public void close() {
		executor.shutdownNow();
	}
}
