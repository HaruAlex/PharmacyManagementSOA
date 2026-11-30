package models.expiry;

/**
 * Payload cấu hình số ngày cảnh báo sớm thuốc cận date (BE-36).
 */
public class ExpiryWindowRequest {

    private Long branchId;
    private Long lotId;
    private int warningDays;
    private Long updatedBy;

    public Long getBranchId() { return branchId; }
    public void setBranchId(Long branchId) { this.branchId = branchId; }
    public Long getLotId() { return lotId; }
    public void setLotId(Long lotId) { this.lotId = lotId; }
    public int getWarningDays() { return warningDays; }
    public void setWarningDays(int warningDays) { this.warningDays = warningDays; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
}