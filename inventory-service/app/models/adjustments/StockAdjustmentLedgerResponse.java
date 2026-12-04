package models.adjustments;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * [BE-73] Kết quả bàn giao của phiếu điều chỉnh tồn có lý do:
 * gồm phiếu điều chỉnh (adjustment) và danh sách bản ghi lưu vết thẻ kho (ledgerEntries).
 */
public class StockAdjustmentLedgerResponse {

    // Phiếu điều chỉnh tồn kho đã tạo kèm danh sách dòng chi tiết (Adjustment record)
    private StockAdjustment adjustment;

    // Danh sách bản ghi lưu vết biến động kho (Stock Ledger) gắn với phiếu điều chỉnh
    private List<StockLedgerRecord> ledgerEntries = new ArrayList<>();

    public StockAdjustmentLedgerResponse() {
    }

    public StockAdjustmentLedgerResponse(StockAdjustment adjustment, List<StockLedgerRecord> ledgerEntries) {
        this.adjustment = adjustment;
        this.ledgerEntries = ledgerEntries != null ? ledgerEntries : new ArrayList<>();
    }

    public StockAdjustment getAdjustment() {
        return adjustment;
    }

    public void setAdjustment(StockAdjustment adjustment) {
        this.adjustment = adjustment;
    }

    public List<StockLedgerRecord> getLedgerEntries() {
        return ledgerEntries;
    }

    public void setLedgerEntries(List<StockLedgerRecord> ledgerEntries) {
        this.ledgerEntries = ledgerEntries != null ? ledgerEntries : new ArrayList<>();
    }

    /**
     * Bản ghi lưu vết biến động tồn kho (Stock Ledger) cho từng dòng điều chỉnh.
     */
    public static class StockLedgerRecord {

        public static final String MOVEMENT_TYPE_ADJUSTMENT = "DIEU_CHINH_TON";
        public static final String REFERENCE_TYPE_ADJUSTMENT = "STOCK_ADJUSTMENT";

        private Long id;
        private Long adjustmentId;     // ID phiếu điều chỉnh tham chiếu
        private String adjustmentCode;   // Mã phiếu điều chỉnh (VD: DC-...)
        private Long branchId;         // Chi nhánh phát sinh biến động
        private Long drugId;           // ID thuốc
        private Long lotId;            // ID lô thuốc
        private String lotNumber;      // Số lô
        private String movementType;   // Loại biến động (DIEU_CHINH_TON)
        private String referenceType;  // Loại chứng từ (STOCK_ADJUSTMENT)
        private int deltaQuantity;     // Số lượng thay đổi (+ tăng, - giảm)
        private int balanceAfter;      // Tồn kho sau khi điều chỉnh
        private String reason;         // Lý do điều chỉnh lưu vết
        private Long createdBy;        // Người thực hiện
        private Instant createdAt;       // Thời điểm ghi nhận lưu vết

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public Long getAdjustmentId() {
            return adjustmentId;
        }

        public void setAdjustmentId(Long adjustmentId) {
            this.adjustmentId = adjustmentId;
        }

        public String getAdjustmentCode() {
            return adjustmentCode;
        }

        public void setAdjustmentCode(String adjustmentCode) {
            this.adjustmentCode = adjustmentCode;
        }

        public Long getBranchId() {
            return branchId;
        }

        public void setBranchId(Long branchId) {
            this.branchId = branchId;
        }

        public Long getDrugId() {
            return drugId;
        }

        public void setDrugId(Long drugId) {
            this.drugId = drugId;
        }

        public Long getLotId() {
            return lotId;
        }

        public void setLotId(Long lotId) {
            this.lotId = lotId;
        }

        public String getLotNumber() {
            return lotNumber;
        }

        public void setLotNumber(String lotNumber) {
            this.lotNumber = lotNumber;
        }

        public String getMovementType() {
            return movementType;
        }

        public void setMovementType(String movementType) {
            this.movementType = movementType;
        }

        public String getReferenceType() {
            return referenceType;
        }

        public void setReferenceType(String referenceType) {
            this.referenceType = referenceType;
        }

        public int getDeltaQuantity() {
            return deltaQuantity;
        }

        public void setDeltaQuantity(int deltaQuantity) {
            this.deltaQuantity = deltaQuantity;
        }

        public int getBalanceAfter() {
            return balanceAfter;
        }

        public void setBalanceAfter(int balanceAfter) {
            this.balanceAfter = balanceAfter;
        }

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }

        public Long getCreatedBy() {
            return createdBy;
        }

        public void setCreatedBy(Long createdBy) {
            this.createdBy = createdBy;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(Instant createdAt) {
            this.createdAt = createdAt;
        }
    }
}