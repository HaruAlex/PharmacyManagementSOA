package services;

import models.stockByLot.StockLot;
import repositories.InventoryRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.math.BigDecimal;
import java.util.List;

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
}