package models.fefo;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Kết quả trả về cho Sales Service sau khi trừ tồn FEFO hoặc hoàn tồn (BE-37).
 */
public class FefoOperationResult {

    public static final String TYPE_DEDUCT = "DEDUCT_FEFO";
    public static final String TYPE_RESTORE = "RESTORE_STOCK";

    public static final String STATUS_DEDUCTED = "DA_TRU_TON";
    public static final String STATUS_RESTORED = "DA_HOAN_TON";

    private String operationId;
    private String operationType;
    private Long branchId;
    private String referenceCode;
    private String status;
    private String note;
    private Long actorId;
    private Instant processedAt;
    private List<FefoLotAllocation> allocations = new ArrayList<>();

    public String getOperationId() { return operationId; }
    public void setOperationId(String operationId) { this.operationId = operationId; }
    public String getOperationType() { return operationType; }
    public void setOperationType(String operationType) { this.operationType = operationType; }
    public Long getBranchId() { return branchId; }
    public void setBranchId(Long branchId) { this.branchId = branchId; }
    public String getReferenceCode() { return referenceCode; }
    public void setReferenceCode(String referenceCode) { this.referenceCode = referenceCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public Long getActorId() { return actorId; }
    public void setActorId(Long actorId) { this.actorId = actorId; }
    public Instant getProcessedAt() { return processedAt; }
    public void setProcessedAt(Instant processedAt) { this.processedAt = processedAt; }
    public List<FefoLotAllocation> getAllocations() { return allocations; }
    public void setAllocations(List<FefoLotAllocation> allocations) { this.allocations = allocations; }
}