package services;

import com.typesafe.config.Config;
import play.Logger;
import play.inject.ApplicationLifecycle;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Singleton
public final class InventoryReconciliationWorker implements AutoCloseable {
	private final InvoiceService invoiceService;
	private final int staleSeconds;
	private final int maxAttempts;
	private final int batchSize;
	private final ScheduledExecutorService executor;

	@Inject
	public InventoryReconciliationWorker(
			InvoiceService invoiceService, Config config, ApplicationLifecycle lifecycle) {
		this.invoiceService = invoiceService;
		int intervalSeconds = config.getInt("inventory.reconciliation.interval-seconds");
		this.staleSeconds = config.getInt("inventory.reconciliation.stale-seconds");
		this.maxAttempts = config.getInt("inventory.reconciliation.max-attempts");
		this.batchSize = config.getInt("inventory.reconciliation.batch-size");
		if (intervalSeconds <= 0 || staleSeconds <= 0 || maxAttempts <= 0 || batchSize <= 0) {
			throw new IllegalArgumentException("Inventory reconciliation settings must be positive");
		}
		this.executor = Executors.newSingleThreadScheduledExecutor(task -> {
			Thread thread = new Thread(task, "sales-inventory-reconciliation");
			thread.setDaemon(true);
			return thread;
		});
		this.executor.scheduleWithFixedDelay(
				this::reconcile, intervalSeconds, intervalSeconds, TimeUnit.SECONDS);
		lifecycle.addStopHook(() -> {
			close();
			return CompletableFuture.completedFuture(null);
		});
	}

	private void reconcile() {
		try {
			invoiceService.reconcileProcessingInvoices(batchSize, staleSeconds, maxAttempts);
		} catch (Exception e) {
			Logger.error("[BE-86] Inventory reconciliation batch failed", e);
		}
	}

	@Override
	public void close() {
		executor.shutdownNow();
	}
}
