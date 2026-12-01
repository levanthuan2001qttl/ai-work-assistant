package com.aiworkassistant.auth.service;

import com.aiworkassistant.common.exception.RateLimitedException;
import com.aiworkassistant.common.ratelimit.FixedWindowRateLimiter;
import java.time.Clock;
import java.time.Duration;
import org.springframework.stereotype.Component;

/**
 * Giới hạn cho các endpoint xác thực:
 * - Đăng nhập sai: tối đa 5 lần/phút theo IP + email (FR-AUTH-06)
 * - Đăng ký: tối đa 10 lần/giờ theo IP (chống tạo tài khoản hàng loạt)
 */
@Component
public class AuthRateLimiter {

    static final int MAX_FAILED_LOGINS = 5;
    static final int MAX_REGISTRATIONS = 10;

    private final FixedWindowRateLimiter failedLogins;
    private final FixedWindowRateLimiter registrations;

    public AuthRateLimiter(Clock clock) {
        this.failedLogins = new FixedWindowRateLimiter(MAX_FAILED_LOGINS, Duration.ofMinutes(1), clock);
        this.registrations = new FixedWindowRateLimiter(MAX_REGISTRATIONS, Duration.ofHours(1), clock);
    }

    public void checkLogin(String ipAddress, String normalizedEmail) {
        failedLogins.retryAfter(loginKey(ipAddress, normalizedEmail)).ifPresent(wait -> {
            throw new RateLimitedException(wait);
        });
    }

    public void recordFailedLogin(String ipAddress, String normalizedEmail) {
        failedLogins.record(loginKey(ipAddress, normalizedEmail));
    }

    public void resetLogin(String ipAddress, String normalizedEmail) {
        failedLogins.reset(loginKey(ipAddress, normalizedEmail));
    }

    /** Kiểm tra và ghi nhận một lần đăng ký từ IP này. */
    public void acquireRegistration(String ipAddress) {
        registrations.retryAfter(ipAddress).ifPresent(wait -> {
            throw new RateLimitedException(wait);
        });
        registrations.record(ipAddress);
    }

    private static String loginKey(String ipAddress, String normalizedEmail) {
        return ipAddress + "|" + normalizedEmail;
    }
}
