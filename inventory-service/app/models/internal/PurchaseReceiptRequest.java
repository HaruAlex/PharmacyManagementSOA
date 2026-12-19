package models.internal;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Request để nhận hàng từ Purchase Service.
 * 
 * Được gửi khi Purchase Service approve một phiếu nhập.
 * Inventory Service sẽ tạo lô, cập nhật tồn và ghi ledger.
 */
public class PurchaseReceiptRequest {
    
    @JsonProperty("idempotencyKey")
    private String idempotencyKey;
    
    @JsonProperty("receiptId")
    private long receiptId;
    
    @JsonProperty("branchId")
    private int branchId;
    
    @JsonProperty("createdBy")
    private int createdBy;
    
    @JsonProperty("action")
    private String action; // "PURCHASE_IN"
    
    @JsonProperty("items")
    private List<PurchaseReceiptItem> items;
    
    @JsonProperty("note")
    private String note;
    
    // Constructors
    
    public PurchaseReceiptRequest() {
    }
    
    public PurchaseReceiptRequest(String idempotencyKey, long receiptId, int branchId, 
                                  int createdBy, String action, List<PurchaseReceiptItem> items, String note) {
        this.idempotencyKey = idempotencyKey;
        this.receiptId = receiptId;
        this.branchId = branchId;
        this.createdBy = createdBy;
        this.action = action;
        this.items = items;
        this.note = note;
    }
    
    // Getters and Setters
    
    public String getIdempotencyKey() {
        return idempotencyKey;
    }
    
    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }
    
    public long getReceiptId() {
        return receiptId;
    }
    
    public void setReceiptId(long receiptId) {
        this.receiptId = receiptId;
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
    
    public String getAction() {
        return action;
    }
    
    public void setAction(String action) {
        this.action = action;
    }
    
    public List<PurchaseReceiptItem> getItems() {
        return items;
    }
    
    public void setItems(List<PurchaseReceiptItem> items) {
        this.items = items;
    }
    
    public String getNote() {
        return note;
    }
    
    public void setNote(String note) {
        this.note = note;
    }
    
    // Validation
    
    public void validate() {
        if (idempotencyKey == null || idempotencyKey.trim().isEmpty()) {
            throw new IllegalArgumentException("idempotencyKey is required");
        }
        if (receiptId <= 0) {
            throw new IllegalArgumentException("receiptId must be positive");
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
        for (PurchaseReceiptItem item : items) {
            item.validate();
        }
    }
    
    @Override
    public String toString() {
        return "PurchaseReceiptRequest{" +
                "idempotencyKey='" + idempotencyKey + '\'' +
                ", receiptId=" + receiptId +
                ", branchId=" + branchId +
                ", createdBy=" + createdBy +
                ", action='" + action + '\'' +
                ", itemCount=" + (items != null ? items.size() : 0) +
                '}';
    }
}
