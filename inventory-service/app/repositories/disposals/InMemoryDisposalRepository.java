package repositories.disposals;

import models.disposals.Disposal;
import models.disposals.DisposalDetail;
import models.disposals.DisposalResult;

import javax.inject.Singleton;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * [BE-74] Triển khai in-memory phục vụ kiểm thử nghiệp vụ.
 */
@Singleton
public class InMemoryDisposalRepository implements DisposalRepository {

    private final Map<Long, Disposal> disposalStore = new ConcurrentHashMap<>();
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
        return Optional.ofNullable(existing);
    }

    @Override
    public synchronized DisposalResult commitDisposal(Disposal disposal) {
        if (disposal.getDetails() == null || disposal.getDetails().isEmpty()) {
            throw new IllegalArgumentException("Phiếu hủy phải có ít nhất một dòng lô thuốc");
        }
        for (DisposalDetail detail : disposal.getDetails()) {
            LotStockSnapshot current = lotStockStore.get(key(disposal.getBranchId(), detail.getLotId()));
            if (current == null || detail.getBeforeQuantity() == null
                    || current.currentQuantity != detail.getBeforeQuantity()) {
                throw new IllegalStateException("Tồn kho lô thuốc đã thay đổi, hãy tải lại dữ liệu");
            }
            if (detail.getQuantity() <= 0 || current.currentQuantity < detail.getQuantity()) {
                throw new IllegalStateException("Không đủ tồn kho để hoàn tất phiếu hủy");
            }
        }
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
        disposalStore.put(disposal.getId(), disposal);
        for (DisposalDetail detail : savedDetails) {
            LotStockSnapshot current = lotStockStore.get(key(disposal.getBranchId(), detail.getLotId()));
            lotStockStore.put(
                    key(disposal.getBranchId(), detail.getLotId()),
                    new LotStockSnapshot(
                            current.branchId, current.drugId, current.lotId, current.lotNumber,
                            current.currentQuantity - detail.getQuantity()));
        }
        return new DisposalResult(disposal, savedDetails);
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
    public Optional<Disposal> approveDisposal(Long disposalId, Long branchScope, Long actorId) {
        return findById(disposalId, branchScope);
    }

    @Override
    public Optional<Disposal> cancelDisposal(Long disposalId, Long branchScope, Long actorId) {
        return findById(disposalId, branchScope).map(disposal -> {
            disposal.setStatus(Disposal.STATUS_CANCELLED);
            return disposal;
        });
    }

    @Override
    public Optional<Disposal> markDisposed(Long disposalId, Long branchScope, Long actorId) {
        return findById(disposalId, branchScope).map(disposal -> {
            disposal.setStatus(Disposal.STATUS_MARKED_DISPOSED);
            return disposal;
        });
    }

    private String key(Long branchId, Long lotId) {
        return branchId + ":" + lotId;
    }
}