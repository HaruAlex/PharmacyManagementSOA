package repositories.disposals;

import com.google.inject.ImplementedBy;
import models.disposals.Disposal;
import models.disposals.DisposalDetail;

import java.util.List;
import java.util.Optional;

/**
 * [BE-74] Hợp đồng lưu trữ cho phiếu hủy thuốc (Disposals) và chi tiết hủy (DisposalDetails).
 */
@ImplementedBy(SqlDisposalRepository.class)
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

    int updateLotStock(Long branchId, Long drugId, Long lotId, int newQuantity);

    Disposal saveDisposal(Disposal disposal);

    default Disposal saveDisposalAtomically(Disposal disposal) {
        Disposal saved = saveDisposal(disposal);
        for (DisposalDetail detail : saved.getDetails()) {
            updateLotStock(saved.getBranchId(), detail.getDrugId(), detail.getLotId(), detail.getAfterQuantity());
        }
        return saved;
    }

    Optional<Disposal> findById(Long disposalId);

    List<Disposal> findByBranchId(Long branchId);

    List<DisposalDetail> findDetailsByDisposalId(Long disposalId);
}