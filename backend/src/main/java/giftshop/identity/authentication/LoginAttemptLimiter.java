package giftshop.identity.authentication;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Slows down password guessing: after {@link #MAX_FAILURES} failed sign-ins for the same
 * email from the same client address, further attempts are refused until the window has
 * passed. Kept in memory, which is enough for a single backend instance.
 */
@Component
public class LoginAttemptLimiter {

    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);
    private static final int CLEANUP_THRESHOLD = 10_000;

    private record FailureWindow(int failures, Instant windowStart) {
    }

    private final Map<String, FailureWindow> failuresByKey = new ConcurrentHashMap<>();
    private final Clock clock;

    LoginAttemptLimiter() {
        this(Clock.systemUTC());
    }

    LoginAttemptLimiter(Clock clock) {
        this.clock = clock;
    }

    public static String keyFor(String email, String clientAddress) {
        return email + "|" + clientAddress;
    }

    public boolean isBlocked(String key) {
        FailureWindow window = failuresByKey.get(key);
        return window != null && !hasExpired(window) && window.failures() >= MAX_FAILURES;
    }

    public void recordFailure(String key) {
        if (failuresByKey.size() > CLEANUP_THRESHOLD) {
            failuresByKey.values().removeIf(this::hasExpired);
        }
        failuresByKey.compute(key, (ignored, window) ->
                window == null || hasExpired(window)
                        ? new FailureWindow(1, clock.instant())
                        : new FailureWindow(window.failures() + 1, window.windowStart()));
    }

    public void recordSuccess(String key) {
        failuresByKey.remove(key);
    }

    /** Seconds until a blocked key may try again (for the Retry-After header). */
    public long secondsUntilRetry(String key) {
        FailureWindow window = failuresByKey.get(key);
        if (window == null) {
            return 0;
        }
        return Math.max(0, Duration.between(clock.instant(), window.windowStart().plus(WINDOW)).toSeconds());
    }

    private boolean hasExpired(FailureWindow window) {
        return !clock.instant().isBefore(window.windowStart().plus(WINDOW));
    }
}
