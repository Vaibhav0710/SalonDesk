package dev.vaibhavjain.salondesk.platform.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * Allows 5 login attempts per email in a 15-minute window; a successful login resets the count.
 * Kept in memory: fine for one server, and a restart only gives attackers a fresh window.
 */
@Component
public class LoginRateLimiter {

    static final int MAX_ATTEMPTS = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);
    private static final int CLEANUP_THRESHOLD = 10_000;

    private record Window(Instant start, int attempts) {}

    private final Clock clock;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public LoginRateLimiter(Clock clock) {
        this.clock = clock;
    }

    /** Counts one attempt for this email. Returns false when the limit is used up. */
    public boolean tryAcquire(String emailLower) {
        Instant now = clock.instant();
        removeExpiredWhenLarge(now);
        Window window = windows.compute(emailLower, (email, old) -> old == null || isExpired(old, now)
                ? new Window(now, 1)
                : new Window(old.start(), old.attempts() + 1));
        return window.attempts() <= MAX_ATTEMPTS;
    }

    public void reset(String emailLower) {
        windows.remove(emailLower);
    }

    private boolean isExpired(Window window, Instant now) {
        return !now.isBefore(window.start().plus(WINDOW));
    }

    /** Stops the map from growing without limit when someone tries many different emails. */
    private void removeExpiredWhenLarge(Instant now) {
        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.values().removeIf(window -> isExpired(window, now));
        }
    }
}
