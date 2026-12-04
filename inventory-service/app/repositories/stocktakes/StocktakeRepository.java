package repositories.stocktakes;

import com.google.inject.ImplementedBy;
import models.stocktakes.Stocktake;

import java.util.List;
import java.util.Optional;

/**
 * Hợp đồng lưu trữ cho BE-33: Kiểm kê kho (Stocktakes).
 * Gắn @ImplementedBy để Guice tự resolve sang InMemoryStocktakeRepository mà không cần tạo Module riêng.
 */
@ImplementedBy(InMemoryStocktakeRepository.class)
public interface StocktakeRepository {

    /**
     * Ảnh chụp một dòng lô tồn kho tại chi nhánh để khởi tạo phiếu kiểm kê.
     */
    class BranchLotSnapshot {
        public final Long drugId;
        public final Long lotId;
        public final String lotNumber;
        public final int currentQuantity;

        public BranchLotSnapshot(Long drugId, Long lotId, String lotNumber, int currentQuantity) {
            this.drugId = drugId;
            this.lotId = lotId;
            this.lotNumber = lotNumber;
            this.currentQuantity = currentQuantity;
        }
    }

    // Lưu mới hoặc cập nhật phiếu kiểm kê
    Stocktake save(Stocktake stocktake);

    // Tìm phiếu kiểm kê theo ID
    Optional<Stocktake> findById(Long id);

    // Liệt kê phiếu kiểm kê (có thể lọc theo branchId và status)
    List<Stocktake> findAll(Long branchId, String status);

    // Lấy danh sách tồn kho hiện tại theo chi nhánh (dùng khi tạo phiếu kiểm kê tự động lấy toàn bộ lô)
    List<BranchLotSnapshot> findBranchLotSnapshots(Long branchId);

    // Lấy tồn kho hiện tại của một lô cụ thể tại chi nhánh
    Optional<BranchLotSnapshot> findBranchLotSnapshot(Long branchId, Long lotId);

    // Cập nhật tồn kho thực tế sau khi chốt phiếu kiểm kê và trả về tồn kho sau điều chỉnh
    int adjustBranchLotStock(Long branchId, Long drugId, Long lotId, int newQuantity);

    // Ghi lịch sử thẻ kho điều chỉnh kiểm kê
    void recordStocktakeLedger(
            Long branchId,
            Long drugId,
            Long lotId,
            Long referenceId,
            int quantityChange,
            int balanceAfter,
            Long userId,
            String note);
}