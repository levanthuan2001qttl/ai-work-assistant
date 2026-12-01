package com.aiworkassistant.notification.api;

import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

/** Nội dung thông báo; mỗi kênh tự định dạng (Telegram: tin nhắn kèm nút bấm…). */
public sealed interface NotificationMessage {

    /** Loại sự kiện ghi vào notification_logs.event_type. */
    String eventType();

    /** Id đối tượng liên quan (ví dụ id lời nhắc), ghi vào notification_logs.reference_id. */
    UUID referenceId();

    /** Nhắc việc (FR-TG-02): tiêu đề, hạn, mức ưu tiên, đường dẫn mở task. */
    record TaskReminder(
            UUID reminderId, UUID taskId, String taskTitle, Instant dueAt, String priority, ZoneId zone, String locale)
            implements NotificationMessage {

        @Override
        public String eventType() {
            return "TASK_REMINDER";
        }

        @Override
        public UUID referenceId() {
            return reminderId;
        }
    }
}
