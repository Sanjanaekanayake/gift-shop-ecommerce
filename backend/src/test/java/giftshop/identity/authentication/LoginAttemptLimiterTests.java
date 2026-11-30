package giftshop.identity.authentication;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class LoginAttemptLimiterTests {

    private final AdjustableClock clock = new AdjustableClock(Instant.parse("2026-12-01T08:00:00Z"));
    private final LoginAttemptLimiter limiter = new LoginAttemptLimiter(clock);
    private final String key = LoginAttemptLimiter.keyFor("admin@example.com", "127.0.0.1");

    @Test
    void blocksAfterTooManyFailures() {
        for (int attempt = 1; attempt < LoginAttemptLimiter.MAX_FAILURES; attempt++) {
            limiter.recordFailure(key);
            assertThat(limiter.isBlocked(key)).isFalse();
        }
        limiter.recordFailure(key);

        assertThat(limiter.isBlocked(key)).isTrue();
        assertThat(limiter.secondsUntilRetry(key)).isEqualTo(LoginAttemptLimiter.WINDOW.toSeconds());
    }

    @Test
    void unblocksWhenTheWindowHasPassed() {
        failMaxTimes();
        clock.advance(LoginAttemptLimiter.WINDOW);

        assertThat(limiter.isBlocked(key)).isFalse();
    }

    @Test
    void successfulSignInClearsFailures() {
        for (int attempt = 1; attempt < LoginAttemptLimiter.MAX_FAILURES; attempt++) {
            limiter.recordFailure(key);
        }
        limiter.recordSuccess(key);
        limiter.recordFailure(key);

        assertThat(limiter.isBlocked(key)).isFalse();
    }

    @Test
    void otherEmailsAndAddressesAreNotAffected() {
        failMaxTimes();

        assertThat(limiter.isBlocked(LoginAttemptLimiter.keyFor("admin@example.com", "10.0.0.9"))).isFalse();
        assertThat(limiter.isBlocked(LoginAttemptLimiter.keyFor("other@example.com", "127.0.0.1"))).isFalse();
    }

    private void failMaxTimes() {
        for (int attempt = 0; attempt < LoginAttemptLimiter.MAX_FAILURES; attempt++) {
            limiter.recordFailure(key);
        }
    }

    private static final class AdjustableClock extends Clock {

        private Instant now;

        AdjustableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
