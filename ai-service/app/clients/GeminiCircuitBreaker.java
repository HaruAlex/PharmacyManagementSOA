package clients;

import javax.inject.Singleton;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Circuit Breaker tách biệt cho Google Gemini API để cô lập lỗi (NFR-02).
 * Mở sau 5 lỗi liên tiếp; sau 30 giây chuyển HALF_OPEN; 2 thành công liên tiếp thì CLOSED.
 */
@Singleton
public class GeminiCircuitBreaker {
    public enum State { CLOSED, OPEN, HALF_OPEN }

    private final int failureThreshold;
    private final int successThreshold;
    private final long openDurationSeconds;

    private final AtomicReference<State> state = new AtomicReference<>(State.CLOSED);
    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private final AtomicInteger consecutiveSuccesses = new AtomicInteger(0);
    private final AtomicReference<Instant> openedAt = new AtomicReference<>(null);

    public GeminiCircuitBreaker() {
        this(5, 2, 30);
    }

    public GeminiCircuitBreaker(int failureThreshold, int successThreshold, long openDurationSeconds) {
        this.failureThreshold = failureThreshold;
        this.successThreshold = successThreshold;
        this.openDurationSeconds = openDurationSeconds;
    }

    public synchronized boolean allowRequest() {
        State current = state.get();
        if (current == State.CLOSED || current == State.HALF_OPEN) {
            return true;
        }
        Instant openTime = openedAt.get();
        if (openTime != null && Instant.now().isAfter(openTime.plusSeconds(openDurationSeconds))) {
            state.set(State.HALF_OPEN);
            consecutiveSuccesses.set(0);
            return true;
        }
        return false;
    }

    public synchronized void recordSuccess() {
        consecutiveFailures.set(0);
        if (state.get() == State.HALF_OPEN) {
            if (consecutiveSuccesses.incrementAndGet() >= successThreshold) {
                state.set(State.CLOSED);
                openedAt.set(null);
                consecutiveSuccesses.set(0);
            }
        }
    }

    public synchronized void recordFailure() {
        consecutiveSuccesses.set(0);
        if (state.get() == State.HALF_OPEN || consecutiveFailures.incrementAndGet() >= failureThreshold) {
            state.set(State.OPEN);
            openedAt.set(Instant.now());
        }
    }

    public State currentState() {
        return state.get();
    }
}
