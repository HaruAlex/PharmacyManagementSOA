package models;

/**
 * BE-86: Error classification for inventory operations
 * 
 * Classifies errors into retriable vs permanent failures
 * to guide compensation and retry logic.
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public enum InventoryErrorType {
    /**
     * Insufficient stock - retriable after restock
     * HTTP 409 or error code "OUT_OF_STOCK"
     */
    OUT_OF_STOCK(409, true, "CANCELLED"),
    
    /**
     * Inventory Service temporarily unavailable - retriable
     * HTTP 503
     */
    SERVICE_UNAVAILABLE(503, true, "PROCESSING"),
    
    /**
     * Request timeout - retriable with backoff
     * HTTP 504 or connection timeout
     */
    TIMEOUT(504, true, "PROCESSING"),
    
    /**
     * Invalid request (bad data, missing fields) - not retriable
     * HTTP 400
     */
    INVALID_REQUEST(400, false, "CANCELLED"),
    
    /**
     * Authorization failed - not retriable
     * HTTP 401, 403
     */
    AUTHORIZATION_FAILED(403, false, "CANCELLED"),
    
    /**
     * Unprocessable entity (business rule violation) - not retriable
     * HTTP 422
     */
    BUSINESS_RULE_VIOLATION(422, false, "CANCELLED"),
    
    /**
     * Unknown/unexpected error - retriable with caution
     * Any other HTTP status or exception
     */
    UNKNOWN(500, true, "PROCESSING");
    
    private final int httpCode;
    private final boolean retriable;
    private final String recommendedInvoiceStatus;
    
    InventoryErrorType(int httpCode, boolean retriable, String recommendedInvoiceStatus) {
        this.httpCode = httpCode;
        this.retriable = retriable;
        this.recommendedInvoiceStatus = recommendedInvoiceStatus;
    }
    
    public int getHttpCode() {
        return httpCode;
    }
    
    public boolean isRetriable() {
        return retriable;
    }
    
    public String getRecommendedInvoiceStatus() {
        return recommendedInvoiceStatus;
    }
    
    /**
     * Classify error from HTTP status code
     */
    public static InventoryErrorType fromHttpStatus(int statusCode) {
        return switch (statusCode) {
            case 400 -> INVALID_REQUEST;
            case 401, 403 -> AUTHORIZATION_FAILED;
            case 409 -> OUT_OF_STOCK;
            case 422 -> BUSINESS_RULE_VIOLATION;
            case 503 -> SERVICE_UNAVAILABLE;
            case 504 -> TIMEOUT;
            default -> UNKNOWN;
        };
    }
    
    /**
     * Classify error from response body
     * Checks for specific error codes like "OUT_OF_STOCK"
     */
    public static InventoryErrorType fromResponseBody(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            return UNKNOWN;
        }
        
        try {
            com.fasterxml.jackson.databind.JsonNode response = 
                play.libs.Json.parse(responseBody);
            String code = response.path("code").asText();
            
            if ("OUT_OF_STOCK".equals(code)) {
                return OUT_OF_STOCK;
            }
            if ("INVALID_REQUEST".equals(code) || "VALIDATION_ERROR".equals(code)) {
                return INVALID_REQUEST;
            }
            if ("AUTHORIZATION_FAILED".equals(code) || "FORBIDDEN".equals(code)) {
                return AUTHORIZATION_FAILED;
            }
            if ("BUSINESS_RULE_VIOLATION".equals(code)) {
                return BUSINESS_RULE_VIOLATION;
            }
        } catch (Exception ignored) {
            // If JSON parsing fails, fall back to UNKNOWN
        }
        
        return UNKNOWN;
    }
    
    /**
     * Classify error from exception
     * Combines HTTP status and response body analysis
     */
    public static InventoryErrorType fromException(Exception e) {
        if (e instanceof clients.InventoryClientException ice) {
            // First check response body for specific error codes
            InventoryErrorType bodyType = fromResponseBody(ice.getResponseBody());
            if (bodyType != UNKNOWN) {
                return bodyType;
            }
            // Fall back to HTTP status
            return fromHttpStatus(ice.getStatusCode());
        }
        
        // Network/timeout exceptions
        if (e instanceof java.net.SocketTimeoutException 
            || e instanceof java.util.concurrent.TimeoutException) {
            return TIMEOUT;
        }
        
        if (e instanceof java.net.ConnectException 
            || e instanceof java.io.IOException) {
            return SERVICE_UNAVAILABLE;
        }
        
        return UNKNOWN;
    }
    
    @Override
    public String toString() {
        return name() + "(HTTP " + httpCode + ", retriable=" + retriable + ")";
    }
}
