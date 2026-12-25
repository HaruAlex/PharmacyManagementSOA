package utils;

/**
 * Ngoại lệ nghiệp vụ/HTTP có mã lỗi ổn định để trả về client.
 */
public class AiApiException extends RuntimeException {
    private final int status;
    private final String code;

    public AiApiException(int status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public AiApiException(int status, String code, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.code = code;
    }

    public int status() {
        return status;
    }

    public String code() {
        return code;
    }
}
