package com.aiworkassistant.reminder.service;

import com.aiworkassistant.reminder.config.ReminderDispatcherProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Chạy {@link ReminderDispatcher} định kỳ. Tắt bằng {@code app.reminders.dispatcher.enabled=false} (profile test). */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnBooleanProperty(name = "app.reminders.dispatcher.enabled", matchIfMissing = true)
public class ReminderJob {

    private final ReminderDispatcher dispatcher;
    private final ReminderDispatcherProperties properties;

    @Scheduled(
            initialDelayString = "${app.reminders.dispatcher.initial-delay:PT10S}",
            fixedDelayString = "${app.reminders.dispatcher.interval:PT15S}")
    public void run() {
        try {
            dispatcher.recoverStuck();
            // Tồn đọng nhiều (ví dụ sau khi máy chủ khởi động lại): xử lý thêm vài lượt ngay
            for (int batch = 0; batch < properties.maxBatchesPerRun(); batch++) {
                if (dispatcher.dispatchDue() < properties.batchSize()) {
                    break;
                }
            }
        } catch (RuntimeException ex) {
            log.error("Reminder job failed", ex);
        }
    }
}
