package services;

public final class InvoiceCompletionCancelledException extends RuntimeException {
	private final long invoiceId;

	public InvoiceCompletionCancelledException(long invoiceId, Throwable cause) {
		super("Stock was restored and invoice was cancelled after completion failed", cause);
		this.invoiceId = invoiceId;
	}

	public long getInvoiceId() {
		return invoiceId;
	}
}
