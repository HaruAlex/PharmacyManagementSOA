package models.internal;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Response sau khi nhận hàng thành công.
 */
public class PurchaseReceiptResponse {
    
    @JsonProperty("success")
    private boolean success;
    
    @JsonProperty("receiptId")
    private long receiptId;
    
    @JsonProperty("lotsCreated")
    private List<LotCreatedInfo> lotsCreated;
    
    @JsonProperty("message")
    private String message;
    
    @JsonProperty("error")
    private String error;
    
    // Constructors
    
    public PurchaseReceiptResponse() {
    }
    
    public PurchaseReceiptResponse(boolean success, long receiptId, 
                                  List<LotCreatedInfo> lotsCreated, String message) {
        this.success = success;
        this.receiptId = receiptId;
        this.lotsCreated = lotsCreated;
        this.message = message;
    }
    
    // Factory methods
    
    public static PurchaseReceiptResponse success(long receiptId, List<LotCreatedInfo> lotsCreated) {
        return new PurchaseReceiptResponse(
            true, 
            receiptId, 
            lotsCreated, 
            "Receipt processed successfully"
        );
    }
    
    public static PurchaseReceiptResponse failure(long receiptId, String error) {
        PurchaseReceiptResponse response = new PurchaseReceiptResponse();
        response.setSuccess(false);
        response.setReceiptId(receiptId);
        response.setError(error);
        response.setMessage("Failed to process receipt");
        return response;
    }
    
    // Getters and Setters
    
    public boolean isSuccess() {
        return success;
    }
    
    public void setSuccess(boolean success) {
        this.success = success;
    }
    
    public long getReceiptId() {
        return receiptId;
    }
    
    public void setReceiptId(long receiptId) {
        this.receiptId = receiptId;
    }
    
    public List<LotCreatedInfo> getLotsCreated() {
        return lotsCreated;
    }
    
    public void setLotsCreated(List<LotCreatedInfo> lotsCreated) {
        this.lotsCreated = lotsCreated;
    }
    
    public String getMessage() {
        return message;
    }
    
    public void setMessage(String message) {
        this.message = message;
    }
    
    public String getError() {
        return error;
    }
    
    public void setError(String error) {
        this.error = error;
    }
    
    @Override
    public String toString() {
        return "PurchaseReceiptResponse{" +
                "success=" + success +
                ", receiptId=" + receiptId +
                ", lotsCreated=" + (lotsCreated != null ? lotsCreated.size() : 0) +
                ", message='" + message + '\'' +
                ", error='" + error + '\'' +
                '}';
    }
}
