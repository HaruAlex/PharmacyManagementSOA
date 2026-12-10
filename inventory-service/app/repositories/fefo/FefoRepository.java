package repositories.fefo;

import models.fefo.FefoOperationResult;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Giao diện lưu trữ cũ chỉ dùng bởi unit test FEFO.
 * Luồng bán hàng thực tế dùng SalesStockRepository với SQL Server.
 */
public interface FefoRepository {

    /**
     * Bản ghi lô thuốc phục vụ chọn lô theo hạn sử dụng (FEFO) và cộng/trừ tồn kho.
     */
    class StockLotRecord {
        public final Long branchId;
        public final Long drugId;
        public final String drugName;
        public final Long lotId;
        public final String lotNumber;
        public final LocalDate expiryDate;
        public int quantity;

        public StockLotRecord(
                Long branchId,
                Long drugId,
                String drugName,
                Long lotId,
                String lotNumber,
                LocalDate expiryDate,
                int quantity
        ) {
            this.branchId = branchId;
            this.drugId = drugId;
            this.drugName = drugName;
            this.lotId = lotId;
            this.lotNumber = lotNumber;
            this.expiryDate = expiryDate;
            this.quantity = quantity;
        }
    }

    List<StockLotRecord> findLotsByBranchAndDrugOrderByExpiryAsc(Long branchId, Long drugId);
    Optional<StockLotRecord> findLotById(Long lotId);
    void saveLot(StockLotRecord lot);
    FefoOperationResult saveOperation(FefoOperationResult operation);
    Optional<FefoOperationResult> findOperationByReferenceCode(String referenceCode);
}