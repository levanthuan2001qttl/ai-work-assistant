package com.aiworkassistant.auth.config;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Giới hạn cho các endpoint xác thực (FR-AUTH-06). Mặc định dùng cho staging/production; profile local nâng
 * giới hạn đăng ký để chạy thử nhiều lần trên cùng máy.
 */
@Validated
@ConfigurationProperties("app.security.rate-limit")
public record AuthRateLimitProperties(
        @DefaultValue("5") @Min(1) int failedLoginsPerMinute,
        @DefaultValue("10") @Min(1) int registrationsPerHour) {}
