package repositories.returns;

import java.util.List;
import java.util.Optional;
import models.returns.SalesReturnResponse;
import models.returns.StockLedgerEntry;

/**
 * Giao dien thao tac ton kho theo lo, ghi Stock Ledger va luu ket qua chong trung lap (idempotency).
 */
public interface SalesReturnRepository {

    long getBatchQuantity(Integer branchId, Long drugId, String lotNumber);

    long addBatchQuantity(Integer branchId, Long drugId, String lotNumber, long quantityToAdd);

    void appendLedgerEntry(StockLedgerEntry entry);

    List<StockLedgerEntry> findLedgerByReferenceId(String referenceId);

    Optional<SalesReturnResponse> findByIdempotencyKey(String idempotencyKey);

    void saveIdempotentResponse(String idempotencyKey, SalesReturnResponse response);
}