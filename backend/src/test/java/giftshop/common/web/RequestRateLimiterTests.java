package giftshop.common.web;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RequestRateLimiterTests {

    private static final class MovableClock extends Clock {
        private Instant now = Instant.parse("2026-12-04T06:00:00Z");

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @Test
    void refusesOnceTheLimitIsReachedUntilTheWindowEnds() {
        MovableClock clock = new MovableClock();
        RequestRateLimiter limiter = new RequestRateLimiter(clock);
        for (int request = 0; request < 3; request++) {
            limiter.count("track", "10.0.0.1", 3, Duration.ofMinutes(1));
        }
        assertThatThrownBy(() -> limiter.count("track", "10.0.0.1", 3, Duration.ofMinutes(1)))
                .isInstanceOf(TooManyRequestsException.class);

        // Other clients and other actions have their own counts.
        assertThatCode(() -> limiter.count("track", "10.0.0.2", 3, Duration.ofMinutes(1))).doesNotThrowAnyException();
        assertThatCode(() -> limiter.count("place-order", "10.0.0.1", 3, Duration.ofMinutes(1))).doesNotThrowAnyException();

        clock.now = clock.now.plus(Duration.ofMinutes(1));
        assertThatCode(() -> limiter.count("track", "10.0.0.1", 3, Duration.ofMinutes(1))).doesNotThrowAnyException();
    }
}
