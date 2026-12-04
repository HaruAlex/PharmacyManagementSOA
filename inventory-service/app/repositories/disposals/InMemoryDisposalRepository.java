package repositories.disposals;

import models.disposals.Disposal;
import models.disposals.DisposalDetail;

import javax.inject.Singleton;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * [BE-74] Triển khai in-memory cho DisposalRepository khi chưa có dữ liệu/DB thật.
 * Tự động seed một số lô thuốc mẫu để kiểm thử cục bộ.
 * TODO: Thay thế bằng truy vấn SQL Server khi nối DB thật.
 */
@Singleton
public class InMemoryDisposalRepository implements DisposalRepository {

    private final Map<Long, Disposal> disposalStore = new ConcurrentHashMap<>();
    private final Map<Long, List<DisposalDetail>> detailStore = new ConcurrentHashMap<>();
    private final Map<String, LotStockSnapshot> lotStockStore = new ConcurrentHashMap<>();

    private final AtomicLong disposalIdSeq = new AtomicLong(1);
    private final AtomicLong detailIdSeq = new AtomicLong(1);

    public InMemoryDisposalRepository() {
        // Dữ liệu lô thuốc mẫu phục vụ test khi chưa nối SQL Server
        seedLotStock(1L, 101L, 301L, "LOT-EXP-01", 60);
        seedLotStock(1L, 102L, 302L, "LOT-DMG-02", 40);
    }

    public void seedLotStock(Long branchId, Long drugId, Long lotId, String lotNumber, int quantity) {
        lotStockStore.put(key(branchId, lotId), new LotStockSnapshot(branchId, drugId, lotId, lotNumber, quantity));
    }

    @Override
    public Optional<LotStockSnapshot> findLotStock(Long branchId, Long lotId) {
        LotStockSnapshot existing = lotStockStore.get(key(branchId, lotId));
        if (existing != null) {
            return Optional.of(existing);
        }
        return Optional.of(new LotStockSnapshot(branchId, null, lotId, "LOT-" + lotId, 0));
    }

    @Override
    public int updateLotStock(Long branchId, Long drugId, Long lotId, int newQuantity) {
        LotStockSnapshot current = lotStockStore.get(key(branchId, lotId));
        Long resolvedDrugId = drugId != null ? drugId : (current != null ? current.drugId : null);
        String lotNumber = current != null ? current.lotNumber : ("LOT-" + lotId);
        lotStockStore.put(key(branchId, lotId), new LotStockSnapshot(branchId, resolvedDrugId, lotId, lotNumber, newQuantity));
        return newQuantity;
    }

    @Override
    public synchronized Disposal saveDisposal(Disposal disposal) {
        if (disposal.getId() == null) {
            disposal.setId(disposalIdSeq.getAndIncrement());
        }

        List<DisposalDetail> savedDetails = new ArrayList<>();
        if (disposal.getDetails() != null) {
            for (DisposalDetail detail : disposal.getDetails()) {
                if (detail.getId() == null) {
                    detail.setId(detailIdSeq.getAndIncrement());
                }
                detail.setDisposalId(disposal.getId());
                savedDetails.add(detail);
            }
        }

        disposal.setDetails(savedDetails);
        detailStore.put(disposal.getId(), new ArrayList<>(savedDetails));
        disposalStore.put(disposal.getId(), disposal);
        return disposal;
    }

    @Override
    public Optional<Disposal> findById(Long disposalId) {
        return Optional.ofNullable(disposalStore.get(disposalId));
    }

    @Override
    public List<Disposal> findByBranchId(Long branchId) {
        return disposalStore.values().stream()
                .filter(d -> branchId == null || branchId.equals(d.getBranchId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<DisposalDetail> findDetailsByDisposalId(Long disposalId) {
        List<DisposalDetail> list = detailStore.get(disposalId);
        return list != null ? new ArrayList<>(list) : List.of();
    }

    private String key(Long branchId, Long lotId) {
        return branchId + ":" + lotId;
    }
}