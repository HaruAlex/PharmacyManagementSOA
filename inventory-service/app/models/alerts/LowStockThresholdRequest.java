package models.alerts;

/**
 * Payload cấu hình lại ngưỡng tồn tối thiểu cho một lô/thuốc tại chi nhánh (BE-35).
 */
public class LowStockThresholdRequest {

    private Long branchId;
    private Long lotId;
    private int minThreshold;
    private Long updatedBy;

    public Long getBranchId() { return branchId; }
    public void setBranchId(Long branchId) { this.branchId = branchId; }
    public Long getLotId() { return lotId; }
    public void setLotId(Long lotId) { this.lotId = lotId; }
    public int getMinThreshold() { return minThreshold; }
    public void setMinThreshold(int minThreshold) { this.minThreshold = minThreshold; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
}