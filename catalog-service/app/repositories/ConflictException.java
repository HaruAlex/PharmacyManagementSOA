package repositories;

/** Báo hiệu yêu cầu hợp lệ nhưng xung đột với dữ liệu Catalog hiện có. */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
