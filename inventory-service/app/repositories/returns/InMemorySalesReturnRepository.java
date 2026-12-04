package repositories.returns;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import javax.inject.Singleton;
import models.returns.SalesReturnResponse;
import models.returns.StockLedgerEntry;

/**
 * Kho luu tru tam trong bo nho cho luong hoan ton Sales va Stock Ledger.
 */
@Singleton
public class InMemorySalesReturnRepository implements SalesReturnRepository {

    // Key dang: "{branchId}:{drugId}:{lotNumber}" -> ton kho hien tai cua lo
    private final Map<String, Long> batchStockMap = new ConcurrentHashMap<>();
    private final List<StockLedgerEntry> ledgerEntries = Collections.synchronizedList(new ArrayList<>());
    private final Map<String, SalesReturnResponse> idempotentCache = new ConcurrentHashMap<>();

    public InMemorySalesReturnRepository() {
        // Seed mot so lo mau ban dau
        batchStockMap.put("1:101:LOT-P01", 120L);
        batchStockMap.put("1:102:LOT-A01", 80L);
    }

    private String batchKey(Integer branchId, Long drugId, String lotNumber) {
        String normalizedLot = (lotNumber == null || lotNumber.isBlank()) ? "DEFAULT" : lotNumber.trim();
        return branchId + ":" + drugId + ":" + normalizedLot;
    }

    @Override
    public long getBatchQuantity(Integer branchId, Long drugId, String lotNumber) {
        return batchStockMap.getOrDefault(batchKey(branchId, drugId, lotNumber), 0L);
    }

    @Override
    public long addBatchQuantity(Integer branchId, Long drugId, String lotNumber, long quantityToAdd) {
        String key = batchKey(branchId, drugId, lotNumber);
        return batchStockMap.merge(key, quantityToAdd, Long::sum);
    }

    @Override
    public void appendLedgerEntry(StockLedgerEntry entry) {
        ledgerEntries.add(entry);
    }

    @Override
    public List<StockLedgerEntry> findLedgerByReferenceId(String referenceId) {
        if (referenceId == null) {
            return List.of();
        }
        synchronized (ledgerEntries) {
            List<StockLedgerEntry> result = new ArrayList<>();
            for (StockLedgerEntry entry : ledgerEntries) {
                if (referenceId.equals(entry.getReferenceId())) {
                    result.add(entry);
                }
            }
            return result;
        }
    }

    @Override
    public Optional<SalesReturnResponse> findByIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(idempotentCache.get(idempotencyKey.trim()));
    }

    @Override
    public void saveIdempotentResponse(String idempotencyKey, SalesReturnResponse response) {
        if (idempotencyKey != null && !idempotencyKey.isBlank() && response != null) {
            idempotentCache.put(idempotencyKey.trim(), response);
        }
    }
}