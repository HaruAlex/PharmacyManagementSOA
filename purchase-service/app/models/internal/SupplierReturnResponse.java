package models.internal;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Response sau khi trả hàng nhà cung cấp thành công.
 */
public class SupplierReturnResponse {
    
    @JsonProperty("success")
    private boolean success;
    
    @JsonProperty("returnId")
    private long returnId;
    
    @JsonProperty("stockReduced")
    private List<StockReducedInfo> stockReduced;
    
    @JsonProperty("message")
    private String message;
    
    @JsonProperty("error")
    private String error;
    
    // Constructors
    
    public SupplierReturnResponse() {
    }
    
    public SupplierReturnResponse(boolean success, long returnId, 
                                 List<StockReducedInfo> stockReduced, String message) {
        this.success = success;
        this.returnId = returnId;
        this.stockReduced = stockReduced;
        this.message = message;
    }
    
    // Factory methods
    
    public static SupplierReturnResponse success(long returnId, List<StockReducedInfo> stockReduced) {
        return new SupplierReturnResponse(
            true,
            returnId,
            stockReduced,
            "Supplier return processed successfully"
        );
    }
    
    public static SupplierReturnResponse failure(long returnId, String error) {
        SupplierReturnResponse response = new SupplierReturnResponse();
        response.setSuccess(false);
        response.setReturnId(returnId);
        response.setError(error);
        response.setMessage("Failed to process supplier return");
        return response;
    }
    
    // Getters and Setters
    
    public boolean isSuccess() {
        return success;
    }
    
    public void setSuccess(boolean success) {
        this.success = success;
    }
    
    public long getReturnId() {
        return returnId;
    }
    
    public void setReturnId(long returnId) {
        this.returnId = returnId;
    }
    
    public List<StockReducedInfo> getStockReduced() {
        return stockReduced;
    }
    
    public void setStockReduced(List<StockReducedInfo> stockReduced) {
        this.stockReduced = stockReduced;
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
        return "SupplierReturnResponse{" +
                "success=" + success +
                ", returnId=" + returnId +
                ", stockReduced=" + (stockReduced != null ? stockReduced.size() : 0) +
                ", message='" + message + '\'' +
                ", error='" + error + '\'' +
                '}';
    }
}
