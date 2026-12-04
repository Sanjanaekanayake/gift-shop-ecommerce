package giftshop.common.web;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Counts requests per action and client in fixed time windows, for public endpoints that could be
 * abused (placing orders, looking up orders). Kept in memory, which is enough for one backend instance;
 * Nginx adds its own limits in production.
 */
@Component
public class RequestRateLimiter {

    private static final int CLEANUP_THRESHOLD = 10_000;

    private record Window(int count, Instant start, Duration length) {

        boolean hasEnded(Instant now) {
            return !now.isBefore(start.plus(length));
        }
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    public RequestRateLimiter(Clock clock) {
        this.clock = clock;
    }

    /**
     * Counts one request and refuses it when the client has already made {@code limit} requests for
     * this action within the window.
     *
     * @throws TooManyRequestsException with a message for the customer
     */
    public void count(String action, String client, int limit, Duration window) {
        Instant now = clock.instant();
        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.values().removeIf(existing -> existing.hasEnded(now));
        }
        Window counted = windows.compute(action + "|" + client, (key, existing) ->
                existing == null || existing.hasEnded(now)
                        ? new Window(1, now, window)
                        : new Window(existing.count() + 1, existing.start(), existing.length()));
        if (counted.count() > limit) {
            long seconds = Math.max(1, Duration.between(now, counted.start().plus(counted.length())).toSeconds());
            throw new TooManyRequestsException("Too many attempts. Please wait a minute and try again.", seconds);
        }
    }
}
