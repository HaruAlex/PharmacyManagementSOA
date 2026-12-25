package services.chat;

import com.typesafe.config.Config;
import utils.AiApiException;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rate limiter cửa sổ trượt (sliding window) cơ bản theo userId (NFR-03).
 */
@Singleton
public class UserRateLimiter {
    private final int maxPerMinute;
    private final int maxPerDay;
    private final ConcurrentHashMap<Integer, Deque<Instant>> requestsByUser = new ConcurrentHashMap<>();

    @Inject
    public UserRateLimiter(Config config) {
        this(
                config.hasPath("ai.rate-limit.per-min") ? config.getInt("ai.rate-limit.per-min") : 20,
                config.hasPath("ai.rate-limit.per-day") ? config.getInt("ai.rate-limit.per-day") : 200);
    }

    public UserRateLimiter(int maxPerMinute, int maxPerDay) {
        this.maxPerMinute = Math.max(1, maxPerMinute);
        this.maxPerDay = Math.max(maxPerMinute, maxPerDay);
    }

    public void checkAndRecord(int userId) {
        checkAndRecord(userId, Instant.now());
    }

    public void checkAndRecord(int userId, Instant now) {
        Deque<Instant> history = requestsByUser.computeIfAbsent(userId, k -> new ArrayDeque<>());
        Instant dayCutoff = now.minus(Duration.ofHours(24));
        Instant minCutoff = now.minus(Duration.ofMinutes(1));

        synchronized (history) {
            while (!history.isEmpty() && history.peekFirst().isBefore(dayCutoff)) {
                history.pollFirst();
            }
            if (history.size() >= maxPerDay) {
                throw new AiApiException(429, "RATE_LIMIT_EXCEEDED",
                        "Bạn đã đạt giới hạn " + maxPerDay + " câu hỏi/ngày. Vui lòng thử lại vào ngày mai.");
            }
            int lastMinute = 0;
            for (Instant ts : history) {
                if (!ts.isBefore(minCutoff)) {
                    lastMinute++;
                }
            }
            if (lastMinute >= maxPerMinute) {
                throw new AiApiException(429, "RATE_LIMIT_EXCEEDED",
                        "Bạn gửi câu hỏi quá nhanh (tối đa " + maxPerMinute + " câu/phút). Vui lòng chờ giây lát.");
            }
            history.addLast(now);
        }
    }
}
