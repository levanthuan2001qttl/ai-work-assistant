package com.aiworkassistant.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class FixedWindowRateLimiterTest {

    /** Clock có thể tua thời gian. */
    static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-01T00:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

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
    void shouldBlockAfterLimitUntilWindowEnds() {
        MutableClock clock = new MutableClock();
        FixedWindowRateLimiter limiter = new FixedWindowRateLimiter(2, Duration.ofMinutes(1), clock);

        limiter.record("k");
        assertThat(limiter.retryAfter("k")).isEmpty();
        limiter.record("k");
        assertThat(limiter.retryAfter("k")).contains(Duration.ofMinutes(1));

        clock.advance(Duration.ofSeconds(45));
        assertThat(limiter.retryAfter("k")).contains(Duration.ofSeconds(15));

        clock.advance(Duration.ofSeconds(15));
        assertThat(limiter.retryAfter("k")).isEmpty();
        limiter.record("k");
        assertThat(limiter.retryAfter("k")).isEmpty();
    }

    @Test
    void shouldTrackKeysIndependentlyAndReset() {
        FixedWindowRateLimiter limiter = new FixedWindowRateLimiter(1, Duration.ofMinutes(1), new MutableClock());

        limiter.record("a");
        assertThat(limiter.retryAfter("a")).isPresent();
        assertThat(limiter.retryAfter("b")).isEmpty();

        limiter.reset("a");
        assertThat(limiter.retryAfter("a")).isEmpty();
    }

    @Test
    void shouldCleanUpExpiredWindowsWhenManyKeys() {
        MutableClock clock = new MutableClock();
        FixedWindowRateLimiter limiter = new FixedWindowRateLimiter(1, Duration.ofSeconds(1), clock);
        for (int i = 0; i <= 10_000; i++) {
            limiter.record("key-" + i);
        }
        clock.advance(Duration.ofSeconds(2));

        limiter.record("fresh");

        assertThat(limiter.retryAfter("key-1")).isEmpty();
        assertThat(limiter.retryAfter("fresh")).isPresent();
    }

    @Test
    void shouldRejectInvalidConfiguration() {
        Clock clock = new MutableClock();
        assertThatThrownBy(() -> new FixedWindowRateLimiter(0, Duration.ofMinutes(1), clock))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new FixedWindowRateLimiter(1, Duration.ZERO, clock))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
