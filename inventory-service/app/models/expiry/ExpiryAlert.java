package models.expiry;

import java.time.Instant;
import java.time.LocalDate;
import java.math.BigDecimal;

/**
 * Thực thể cảnh báo thuốc cận date / hết hạn sử dụng (BE-36).
 */
public class ExpiryAlert {

    public static final String STATUS_OPEN = "DANG_CANH_BAO";
    public static final String STATUS_RESOLVED = "DA_XU_LY";
    public static final String STATUS_IGNORED = "BO_QUA";

    public static final String SEVERITY_EXPIRED = "DA_HET_HAN";
    public static final String SEVERITY_CRITICAL = "KHAN_CAP";
    public static final String SEVERITY_WARNING = "SAP_HET_HAN";

    private Long id;
    private String alertCode;
    private Long branchId;
    private Long drugId;
    private String drugName;
    private Long lotId;
    private String lotNumber;
    private LocalDate expiryDate;
    private long daysRemaining;
    private BigDecimal remainingQuantity;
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
    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public long getDaysRemaining() { return daysRemaining; }
    public void setDaysRemaining(long daysRemaining) { this.daysRemaining = daysRemaining; }
    public BigDecimal getRemainingQuantity() { return remainingQuantity; }
    public void setRemainingQuantity(BigDecimal remainingQuantity) { this.remainingQuantity = remainingQuantity; }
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