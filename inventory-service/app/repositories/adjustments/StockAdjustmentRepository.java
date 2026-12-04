package repositories.adjustments;

import com.google.inject.ImplementedBy;
import models.adjustments.StockAdjustment;
import models.adjustments.StockAdjustmentLedgerResponse;

import java.util.List;
import java.util.Optional;

/**
 * Giao diện lưu trữ cho phiếu điều chỉnh tồn kho (BE-34) và tồn kho lô theo chi nhánh.
 * Dùng @ImplementedBy để Guice tự động trỏ tới InMemoryStockAdjustmentRepository
 * mà không cần tạo thêm file module cấu hình riêng.
 */
@ImplementedBy(InMemoryStockAdjustmentRepository.class)
public interface StockAdjustmentRepository {

    /**
     * Đại diện cho bản ghi tồn kho hiện tại của một lô thuốc tại một chi nhánh.
     */
    class BranchLotStock {
        public final Long branchId;      // ID chi nhánh
        public final Long drugId;        // ID thuốc
        public final Long lotId;         // ID lô thuốc
        public final String lotNumber;   // Số lô hiển thị
        public int currentQuantity;      // Số lượng tồn hiện tại

        public BranchLotStock(Long branchId, Long drugId, Long lotId, String lotNumber, int currentQuantity) {
            this.branchId = branchId;
            this.drugId = drugId;
            this.lotId = lotId;
            this.lotNumber = lotNumber;
            this.currentQuantity = currentQuantity;
        }
    }

    // Lưu mới hoặc cập nhật phiếu điều chỉnh tồn kho
    StockAdjustment save(StockAdjustment adjustment);

    // Tìm phiếu điều chỉnh theo ID
    Optional<StockAdjustment> findById(Long id);

    // Lấy danh sách phiếu điều chỉnh, có thể lọc theo chi nhánh và trạng thái
    List<StockAdjustment> findAll(Long branchId, String status);

    // Sinh số thứ tự tăng dần trong ngày theo tiền tố ngày (vd: 20261129) để tạo mã phiếu DC-...
    long nextSequenceForToday(String datePrefix);

    // Tra cứu tồn kho của một lô tại một chi nhánh cụ thể
    Optional<BranchLotStock> findBranchLotStock(Long branchId, Long lotId);

    // Cập nhật lại số lượng tồn kho mới cho lô tại chi nhánh sau khi duyệt điều chỉnh
    void updateBranchLotQuantity(Long branchId, Long lotId, int newQuantity);

    // Ghi nhận biến động điều chỉnh tồn kho vào sổ cái (ledger)
    void recordAdjustmentLedger(Long adjustmentId, Long branchId, Long drugId, Long lotId, int deltaQuantity, String reason);

    // [BE-73] Lưu bản ghi lưu vết Stock Ledger chi tiết cho từng dòng điều chỉnh
    StockAdjustmentLedgerResponse.StockLedgerRecord saveLedgerRecord(
            StockAdjustmentLedgerResponse.StockLedgerRecord record);

    // [BE-73] Lấy danh sách bản ghi lưu vết Stock Ledger theo ID phiếu điều chỉnh
    List<StockAdjustmentLedgerResponse.StockLedgerRecord> findLedgerByAdjustmentId(Long adjustmentId);
}
