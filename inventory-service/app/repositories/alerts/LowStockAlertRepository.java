package repositories.alerts;

import com.google.inject.ImplementedBy;
import models.alerts.LowStockAlert;

import java.util.List;
import java.util.Optional;

/**
 * Giao diện lưu trữ cho cảnh báo tồn tối thiểu (BE-35) và tồn kho/ngưỡng theo lô-chi nhánh.
 * Dùng @ImplementedBy để Guice tự động bind tới InMemoryLowStockAlertRepository.
 */
@ImplementedBy(InMemoryLowStockAlertRepository.class)
public interface LowStockAlertRepository {

    /**
     * Bản ghi tồn kho hiện tại và ngưỡng tối thiểu của một lô thuốc tại chi nhánh.
     */
    class StockThresholdRecord {
        public final Long branchId;
        public final Long drugId;
        public final String drugName;
        public final Long lotId;
        public final String lotNumber;
        public int currentQuantity;
        public int minThreshold;

        public StockThresholdRecord(
                Long branchId,
                Long drugId,
                String drugName,
                Long lotId,
                String lotNumber,
                int currentQuantity,
                int minThreshold
        ) {
            this.branchId = branchId;
            this.drugId = drugId;
            this.drugName = drugName;
            this.lotId = lotId;
            this.lotNumber = lotNumber;
            this.currentQuantity = currentQuantity;
            this.minThreshold = minThreshold;
        }
    }

    // Lưu mới hoặc cập nhật bản ghi cảnh báo
    LowStockAlert save(LowStockAlert alert);

    // Tìm cảnh báo theo ID
    Optional<LowStockAlert> findById(Long id);

    // Tìm cảnh báo hiện tại (thường là đang mở) theo chi nhánh và lô
    Optional<LowStockAlert> findOpenByBranchAndLot(Long branchId, Long lotId);

    // Lấy danh sách cảnh báo, hỗ trợ lọc theo branchId, status và severity
    List<LowStockAlert> findAll(Long branchId, String status, String severity);

    // Sinh số thứ tự tăng dần trong ngày để tạo mã cảnh báo CB-...
    long nextSequenceForToday(String datePrefix);

    // Lấy toàn bộ bản ghi tồn kho + ngưỡng theo chi nhánh (branchId == null lấy tất cả)
    List<StockThresholdRecord> findStockRecords(Long branchId);

    // Tra cứu bản ghi tồn kho + ngưỡng của 1 lô tại 1 chi nhánh
    Optional<StockThresholdRecord> findStockRecord(Long branchId, Long lotId);

    // Cập nhật ngưỡng tồn tối thiểu mới cho lô tại chi nhánh
    void updateMinThreshold(Long branchId, Long lotId, int newThreshold);
}