package services.chat;

import org.junit.jupiter.api.Test;
import utils.AiApiException;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserRateLimiterTest {
    @Test
    void enforcesPerMinuteAndPerDayLimits() {
        UserRateLimiter limiter = new UserRateLimiter(2, 3);
        Instant t0 = Instant.parse("2026-12-25T10:00:00Z");

        limiter.checkAndRecord(1, t0);
        limiter.checkAndRecord(1, t0.plusSeconds(10));
        assertThatThrownBy(() -> limiter.checkAndRecord(1, t0.plusSeconds(20)))
                .isInstanceOf(AiApiException.class)
                .satisfies(ex -> assertThat(((AiApiException) ex).status()).isEqualTo(429));

        // Sau 2 phút, được gửi thêm 1 câu (đạt giới hạn 3 câu/ngày)
        limiter.checkAndRecord(1, t0.plusSeconds(120));
        assertThatThrownBy(() -> limiter.checkAndRecord(1, t0.plusSeconds(180)))
                .isInstanceOf(AiApiException.class)
                .satisfies(ex -> assertThat(((AiApiException) ex).code()).isEqualTo("RATE_LIMIT_EXCEEDED"));
    }
}
