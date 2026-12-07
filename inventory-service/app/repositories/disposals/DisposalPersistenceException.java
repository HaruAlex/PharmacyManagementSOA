package repositories.disposals;

public class DisposalPersistenceException extends RuntimeException {
    public DisposalPersistenceException(String message, Throwable cause) {
        super(message, cause);
    }

    public DisposalPersistenceException(String message) {
        super(message);
    }
}
