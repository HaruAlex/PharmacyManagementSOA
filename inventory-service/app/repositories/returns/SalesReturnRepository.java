package repositories.returns;

import java.util.List;
import models.returns.SalesReturnRequest;
import models.returns.SalesReturnResponse;
import models.returns.StockLedgerEntry;

/**
 * Giao dien thao tac ton kho theo lo, ghi Stock Ledger va luu ket qua chong trung lap (idempotency).
 */
public interface SalesReturnRepository {

    SalesReturnResponse processSalesReturn(SalesReturnRequest request);

    List<StockLedgerEntry> findLedgerByReferenceId(String referenceId);
}