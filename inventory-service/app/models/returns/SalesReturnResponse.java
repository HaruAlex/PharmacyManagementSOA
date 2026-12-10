package models.returns;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Ket qua ban giao cua BE-75: trang thai xu ly hoan ton, tong so luong hoan
 * va danh sach but toan Stock Ledger da ghi nhan.
 */
public class SalesReturnResponse {
    private final String returnCode;
    private final String salesOrderId;
    private final Integer branchId;
    private final String status;
    private final boolean idempotentReplay;
    private final BigDecimal totalReturnedQuantity;
    private final Instant processedAt;
    private final List<SalesReturnLineResult> lines;
    private final List<StockLedgerEntry> ledgerEntries;

    public SalesReturnResponse(
            String returnCode,
            String salesOrderId,
            Integer branchId,
            String status,
            boolean idempotentReplay,
            BigDecimal totalReturnedQuantity,
            Instant processedAt,
            List<SalesReturnLineResult> lines,
            List<StockLedgerEntry> ledgerEntries
    ) {
        this.returnCode = returnCode;
        this.salesOrderId = salesOrderId;
        this.branchId = branchId;
        this.status = status;
        this.idempotentReplay = idempotentReplay;
        this.totalReturnedQuantity = totalReturnedQuantity;
        this.processedAt = processedAt;
        this.lines = lines;
        this.ledgerEntries = ledgerEntries;
    }

    public String getReturnCode() { return returnCode; }
    public String getSalesOrderId() { return salesOrderId; }
    public Integer getBranchId() { return branchId; }
    public String getStatus() { return status; }
    public boolean isIdempotentReplay() { return idempotentReplay; }
    public BigDecimal getTotalReturnedQuantity() { return totalReturnedQuantity; }
    public Instant getProcessedAt() { return processedAt; }
    public List<SalesReturnLineResult> getLines() { return lines; }
    public List<StockLedgerEntry> getLedgerEntries() { return ledgerEntries; }
}