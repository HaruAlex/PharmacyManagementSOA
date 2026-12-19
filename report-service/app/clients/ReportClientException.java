package clients;

/**
 * ReportClientException - Exception for report service client errors.
 * 
 * Thrown when calling internal report APIs fails.
 * 
 * Part of Phase 3: SOA Fix - Aggregation API Pattern
 * 
 * @author Nhóm 4 - Đại học Quy Nhơn
 */
public class ReportClientException extends RuntimeException {
    
    private final int statusCode;
    
    public ReportClientException(String message) {
        super(message);
        this.statusCode = 500;
    }
    
    public ReportClientException(String message, int statusCode) {
        super(message);
        this.statusCode = statusCode;
    }
    
    public ReportClientException(String message, Throwable cause) {
        super(message, cause);
        this.statusCode = 500;
    }
    
    public ReportClientException(String message, int statusCode, Throwable cause) {
        super(message, cause);
        this.statusCode = statusCode;
    }
    
    public int getStatusCode() {
        return statusCode;
    }
}
