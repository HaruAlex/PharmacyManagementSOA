package repositories.disposals;

import com.google.inject.ImplementedBy;
import models.disposals.Disposal;
import models.disposals.DisposalResult;

import java.util.List;
import java.util.Optional;

/**
 * [BE-74] Hợp đồng lưu trữ cho phiếu hủy thuốc (Disposals) và chi tiết hủy (DisposalDetails).
 */
@ImplementedBy(JdbcDisposalRepository.class)
public interface DisposalRepository {

    /**
     * Ảnh chụp tồn hiện tại của lô thuốc tại chi nhánh trước khi xuất hủy.
     */
    class LotStockSnapshot {
        public final Long branchId;
        public final Long drugId;
        public final Long lotId;
        public final String lotNumber;
        public final int currentQuantity;

        public LotStockSnapshot(Long branchId, Long drugId, Long lotId, String lotNumber, int currentQuantity) {
            this.branchId = branchId;
            this.drugId = drugId;
            this.lotId = lotId;
            this.lotNumber = lotNumber;
            this.currentQuantity = currentQuantity;
        }
    }

    Optional<LotStockSnapshot> findLotStock(Long branchId, Long lotId);

    DisposalResult commitDisposal(Disposal disposal);

    Optional<Disposal> findById(Long disposalId);

    default Optional<Disposal> findById(Long disposalId, Long branchScope) {
        return findById(disposalId)
                .filter(disposal -> branchScope == null || branchScope.equals(disposal.getBranchId()));
    }

    List<Disposal> findByBranchId(Long branchId);

    Optional<Disposal> approveDisposal(Long disposalId, Long branchScope, Long actorId);

    Optional<Disposal> cancelDisposal(Long disposalId, Long branchScope, Long actorId);

    Optional<Disposal> markDisposed(Long disposalId, Long branchScope, Long actorId);
}