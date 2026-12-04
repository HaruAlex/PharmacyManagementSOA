package models;

import java.math.BigDecimal;

public final class OutOfStockException extends RuntimeException {
	private final long drugId;
	private final BigDecimal available;

	public OutOfStockException(long drugId, BigDecimal available) {
		super("Insufficient eligible stock for drug " + drugId + "; available: " + available);
		this.drugId = drugId;
		this.available = available;
	}

	public long getDrugId() {
		return drugId;
	}

	public BigDecimal getAvailable() {
		return available;
	}
}
