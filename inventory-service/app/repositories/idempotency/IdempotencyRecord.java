package repositories.idempotency;

import java.time.Instant;
import java.util.Objects;

/**
 * Record đại diện cho một idempotency entry trong database.
 * 
 * Immutable value object.
 */
public class IdempotencyRecord {
    
    private final String idempotencyKey;
    private final String endpoint;
    private final String httpMethod;
    private final String requestBody;
    private final String responseBody;
    private final Integer responseStatusCode;
    private final String status; // PROCESSING, COMPLETED, FAILED
    private final String errorMessage;
    private final Instant createdAt;
    private final Instant completedAt;
    private final int version;
    
    public IdempotencyRecord(
            String idempotencyKey,
            String endpoint,
            String httpMethod,
            String requestBody,
            String responseBody,
            Integer responseStatusCode,
            String status,
            String errorMessage,
            Instant createdAt,
            Instant completedAt,
            int version) {
        this.idempotencyKey = idempotencyKey;
        this.endpoint = endpoint;
        this.httpMethod = httpMethod;
        this.requestBody = requestBody;
        this.responseBody = responseBody;
        this.responseStatusCode = responseStatusCode;
        this.status = status;
        this.errorMessage = errorMessage;
        this.createdAt = createdAt;
        this.completedAt = completedAt;
        this.version = version;
    }
    
    // Getters
    
    public String getIdempotencyKey() {
        return idempotencyKey;
    }
    
    public String getEndpoint() {
        return endpoint;
    }
    
    public String getHttpMethod() {
        return httpMethod;
    }
    
    public String getRequestBody() {
        return requestBody;
    }
    
    public String getResponseBody() {
        return responseBody;
    }
    
    public Integer getResponseStatusCode() {
        return responseStatusCode;
    }
    
    public String getStatus() {
        return status;
    }
    
    public String getErrorMessage() {
        return errorMessage;
    }
    
    public Instant getCreatedAt() {
        return createdAt;
    }
    
    public Instant getCompletedAt() {
        return completedAt;
    }
    
    public int getVersion() {
        return version;
    }
    
    // Helper methods
    
    public boolean isProcessing() {
        return "PROCESSING".equals(status);
    }
    
    public boolean isCompleted() {
        return "COMPLETED".equals(status);
    }
    
    public boolean isFailed() {
        return "FAILED".equals(status);
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        IdempotencyRecord that = (IdempotencyRecord) o;
        return version == that.version &&
                Objects.equals(idempotencyKey, that.idempotencyKey) &&
                Objects.equals(endpoint, that.endpoint) &&
                Objects.equals(httpMethod, that.httpMethod) &&
                Objects.equals(status, that.status);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(idempotencyKey, endpoint, httpMethod, status, version);
    }
    
    @Override
    public String toString() {
        return "IdempotencyRecord{" +
                "idempotencyKey='" + idempotencyKey + '\'' +
                ", endpoint='" + endpoint + '\'' +
                ", httpMethod='" + httpMethod + '\'' +
                ", status='" + status + '\'' +
                ", createdAt=" + createdAt +
                ", completedAt=" + completedAt +
                ", version=" + version +
                '}';
    }
}
