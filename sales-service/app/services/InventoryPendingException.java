package services;

public final class InventoryPendingException extends RuntimeException {
	private final long invoiceId;

	public InventoryPendingException(long invoiceId, Throwable cause) {
		super("Inventory result is pending reconciliation for invoice " + invoiceId, cause);
		this.invoiceId = invoiceId;
	}

	public long getInvoiceId() {
		return invoiceId;
	}
}
