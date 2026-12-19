package models.internal;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Request để trả hàng cho nhà cung cấp từ Purchase Service.
 */
public class SupplierReturnRequest {
    
    @JsonProperty("idempotencyKey")
    private String idempotencyKey;
    
    @JsonProperty("returnId")
    private long returnId;
    
    @JsonProperty("branchId")
    private int branchId;
    
    @JsonProperty("createdBy")
    private int createdBy;
    
    @JsonProperty("items")
    private List<SupplierReturnItem> items;
    
    @JsonProperty("reason")
    private String reason;
    
    // Constructors
    
    public SupplierReturnRequest() {
    }
    
    public SupplierReturnRequest(String idempotencyKey, long returnId, int branchId,
                                int createdBy, List<SupplierReturnItem> items, String reason) {
        this.idempotencyKey = idempotencyKey;
        this.returnId = returnId;
        this.branchId = branchId;
        this.createdBy = createdBy;
        this.items = items;
        this.reason = reason;
    }
    
    // Getters and Setters
    
    public String getIdempotencyKey() {
        return idempotencyKey;
    }
    
    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }
    
    public long getReturnId() {
        return returnId;
    }
    
    public void setReturnId(long returnId) {
        this.returnId = returnId;
    }
    
    public int getBranchId() {
        return branchId;
    }
    
    public void setBranchId(int branchId) {
        this.branchId = branchId;
    }
    
    public int getCreatedBy() {
        return createdBy;
    }
    
    public void setCreatedBy(int createdBy) {
        this.createdBy = createdBy;
    }
    
    public List<SupplierReturnItem> getItems() {
        return items;
    }
    
    public void setItems(List<SupplierReturnItem> items) {
        this.items = items;
    }
    
    public String getReason() {
        return reason;
    }
    
    public void setReason(String reason) {
        this.reason = reason;
    }
    
    // Validation
    
    public void validate() {
        if (idempotencyKey == null || idempotencyKey.trim().isEmpty()) {
            throw new IllegalArgumentException("idempotencyKey is required");
        }
        if (returnId <= 0) {
            throw new IllegalArgumentException("returnId must be positive");
        }
        if (branchId <= 0) {
            throw new IllegalArgumentException("branchId must be positive");
        }
        if (createdBy <= 0) {
            throw new IllegalArgumentException("createdBy must be positive");
        }
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("items cannot be empty");
        }
        
        // Validate each item
        for (SupplierReturnItem item : items) {
            item.validate();
        }
    }
    
    @Override
    public String toString() {
        return "SupplierReturnRequest{" +
                "idempotencyKey='" + idempotencyKey + '\'' +
                ", returnId=" + returnId +
                ", branchId=" + branchId +
                ", createdBy=" + createdBy +
                ", itemCount=" + (items != null ? items.size() : 0) +
                ", reason='" + reason + '\'' +
                '}';
    }
}
