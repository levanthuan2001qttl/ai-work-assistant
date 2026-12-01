package com.aiworkassistant.reminder.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Job gửi lời nhắc (docs/Architecture.md §4.1). Chu kỳ chạy đặt bằng {@code app.reminders.dispatcher.interval}
 * (mặc định PT15S, đọc trực tiếp trong {@code @Scheduled}).
 *
 * @param enabled tắt trong test để test tự gọi {@code ReminderDispatcher}
 * @param batchSize số lời nhắc nhận mỗi lượt
 * @param lockDuration lời nhắc PROCESSING quá thời gian này (máy chủ chết giữa chừng) được đưa về PENDING
 * @param maxBatchesPerRun số lượt tối đa trong một lần chạy khi tồn đọng nhiều
 */
@Validated
@ConfigurationProperties("app.reminders.dispatcher")
public record ReminderDispatcherProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("100") @Min(1) @Max(1000) int batchSize,
        @DefaultValue("5m") Duration lockDuration,
        @DefaultValue("10") @Min(1) int maxBatchesPerRun) {}
