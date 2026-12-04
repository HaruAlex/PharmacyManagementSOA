package services;

import models.stockByLot.StockLot;
import models.stockByLot.BranchDrugStock;
import repositories.InventoryRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Tầng nghiệp vụ xử lý tra cứu tồn kho theo từng lô thuốc (Stock By Lot - BE-28).
 */
@Singleton
public class InventoryService {

    private final InventoryRepository inventoryRepository;

    @Inject
    public InventoryService(InventoryRepository inventoryRepository) {
        this.inventoryRepository = inventoryRepository;
    }

    /**
     * Lấy danh sách các lô tồn kho theo từ khóa tìm kiếm tùy chọn.
     */
    public List<StockLot> getStockByLots(String keyword, Long branchScope) {
        return inventoryRepository.findAllLots(keyword, branchScope);
    }

    /**
     * Lấy danh sách các lô tồn kho theo mã thuốc.
     */
    public List<StockLot> getStockByMedicineId(String medicineId, Long branchScope) {
        return inventoryRepository.findLotsByMedicineId(medicineId, branchScope);
    }

    /**
     * Tính tổng số lượng tồn kho cộng dồn từ danh sách lô.
     */
    public BigDecimal calculateTotalQuantity(List<StockLot> lots) {
        return lots.stream()
                .map(StockLot::getQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Trả số lượng tồn tổng hợp của chi nhánh, không để lộ thông tin từng lô. */
    public Optional<BranchDrugStock> getBranchDrugStock(long branchId, long drugId) {
        return inventoryRepository.findBranchDrugStock(branchId, drugId);
    }
}