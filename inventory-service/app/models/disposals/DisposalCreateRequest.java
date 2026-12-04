package models.disposals;

import java.util.ArrayList;
import java.util.List;

/**
 * [BE-74] Payload tạo phiếu hủy thuốc hết hạn hoặc hư hỏng.
 */
public class DisposalCreateRequest {

    private Long branchId;
    private Long createdBy;
    private String reason;                                   // Lý do hủy (hết hạn / hư hỏng)
    private String note;
    private List<DisposalDetailRequest> details = new ArrayList<>();

    public Long getBranchId() {
        return branchId;
    }

    public void setBranchId(Long branchId) {
        this.branchId = branchId;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public List<DisposalDetailRequest> getDetails() {
        return details;
    }

    public void setDetails(List<DisposalDetailRequest> details) {
        this.details = details != null ? details : new ArrayList<>();
    }

    /**
     * Thông tin từng lô thuốc cần hủy.
     */
    public static class DisposalDetailRequest {
        private Long drugId;
        private Long lotId;
        private String lotNumber;
        private int quantity;          // Số lượng cần hủy (> 0)
        private String disposalReason; // HET_HAN / HU_HONG hoặc lý do cụ thể
        private String note;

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

        public int getQuantity() {
            return quantity;
        }

        public void setQuantity(int quantity) {
            this.quantity = quantity;
        }

        public String getDisposalReason() {
            return disposalReason;
        }

        public void setDisposalReason(String disposalReason) {
            this.disposalReason = disposalReason;
        }

        public String getNote() {
            return note;
        }

        public void setNote(String note) {
            this.note = note;
        }
    }
}