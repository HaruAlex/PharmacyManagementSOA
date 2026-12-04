package models.alerts;

import java.time.Instant;

/**
 * Thực thể cảnh báo tồn kho tối thiểu (BE-35 — Low Stock Alert).
 */
public class LowStockAlert {

    // Trạng thái cảnh báo đang mở, cần chú ý/xử lý
    public static final String STATUS_OPEN = "DANG_CANH_BAO";
    // Trạng thái đã xử lý (đã nhập thêm hàng hoặc tồn kho đã vượt ngưỡng tối thiểu)
    public static final String STATUS_RESOLVED = "DA_XU_LY";
    // Trạng thái bỏ qua tạm thời theo quyết định vận hành
    public static final String STATUS_IGNORED = "BO_QUA";

    // Mức độ cảnh báo dựa trên số lượng tồn so với ngưỡng tối thiểu
    public static final String SEVERITY_OUT_OF_STOCK = "HET_HANG";
    public static final String SEVERITY_CRITICAL = "KHAN_CAP";
    public static final String SEVERITY_LOW = "DUOI_NGUONG";

    private Long id;
    // Mã cảnh báo, ví dụ: CB-20261129-0001
    private String alertCode;
    private Long branchId;
    private Long drugId;
    private String drugName;
    private Long lotId;
    private String lotNumber;
    // Số lượng tồn kho hiện tại
    private int currentQuantity;
    // Ngưỡng tồn kho tối thiểu cho phép
    private int minThreshold;
    // Số lượng thiếu so với ngưỡng tối thiểu (minThreshold - currentQuantity)
    private int shortageQuantity;
    private String severity;
    private String status;
    private String note;
    private Long resolvedBy;
    private Instant detectedAt;
    private Instant updatedAt;
    private Instant resolvedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getAlertCode() { return alertCode; }
    public void setAlertCode(String alertCode) { this.alertCode = alertCode; }
    public Long getBranchId() { return branchId; }
    public void setBranchId(Long branchId) { this.branchId = branchId; }
    public Long getDrugId() { return drugId; }
    public void setDrugId(Long drugId) { this.drugId = drugId; }
    public String getDrugName() { return drugName; }
    public void setDrugName(String drugName) { this.drugName = drugName; }
    public Long getLotId() { return lotId; }
    public void setLotId(Long lotId) { this.lotId = lotId; }
    public String getLotNumber() { return lotNumber; }
    public void setLotNumber(String lotNumber) { this.lotNumber = lotNumber; }
    public int getCurrentQuantity() { return currentQuantity; }
    public void setCurrentQuantity(int currentQuantity) { this.currentQuantity = currentQuantity; }
    public int getMinThreshold() { return minThreshold; }
    public void setMinThreshold(int minThreshold) { this.minThreshold = minThreshold; }
    public int getShortageQuantity() { return shortageQuantity; }
    public void setShortageQuantity(int shortageQuantity) { this.shortageQuantity = shortageQuantity; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public Long getResolvedBy() { return resolvedBy; }
    public void setResolvedBy(Long resolvedBy) { this.resolvedBy = resolvedBy; }
    public Instant getDetectedAt() { return detectedAt; }
    public void setDetectedAt(Instant detectedAt) { this.detectedAt = detectedAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public Instant getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }
}