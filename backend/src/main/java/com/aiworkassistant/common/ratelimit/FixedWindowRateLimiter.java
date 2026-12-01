package com.aiworkassistant.common.ratelimit;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Giới hạn số lần theo cửa sổ thời gian cố định, lưu trong bộ nhớ (đủ cho 1 instance). Khi chạy nhiều instance
 * cần chuyển sang Redis (docs/Architecture.md §10).
 */
public class FixedWindowRateLimiter {

    private static final int CLEANUP_THRESHOLD = 10_000;

    private record Window(Instant start, int count) {}

    private final int limit;
    private final Duration window;
    private final Clock clock;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public FixedWindowRateLimiter(int limit, Duration window, Clock clock) {
        if (limit < 1 || window.isNegative() || window.isZero()) {
            throw new IllegalArgumentException("limit must be >= 1 and window must be positive");
        }
        this.limit = limit;
        this.window = window;
        this.clock = clock;
    }

    /** Nếu key đã đạt giới hạn trong cửa sổ hiện tại, trả về thời gian cần chờ; ngược lại trả rỗng. */
    public Optional<Duration> retryAfter(String key) {
        Instant now = clock.instant();
        Window current = windows.get(key);
        if (current == null || isExpired(current, now) || current.count() < limit) {
            return Optional.empty();
        }
        return Optional.of(Duration.between(now, current.start().plus(window)));
    }

    /** Ghi nhận một lần cho key. */
    public void record(String key) {
        Instant now = clock.instant();
        windows.compute(
                key,
                (k, current) -> current == null || isExpired(current, now)
                        ? new Window(now, 1)
                        : new Window(current.start(), current.count() + 1));
        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.values().removeIf(w -> isExpired(w, now));
        }
    }

    public void reset(String key) {
        windows.remove(key);
    }

    private boolean isExpired(Window w, Instant now) {
        return !now.isBefore(w.start().plus(window));
    }
}
