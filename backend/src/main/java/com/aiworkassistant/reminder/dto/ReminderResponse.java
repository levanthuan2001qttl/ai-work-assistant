package com.aiworkassistant.reminder.dto;

import com.aiworkassistant.reminder.domain.ReminderStatus;
import com.aiworkassistant.reminder.domain.ReminderType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record ReminderResponse(
        UUID id,
        UUID taskId,
        ReminderType type,

        @Schema(nullable = true, description = "Số phút nhắc trước hạn (chỉ có với BEFORE_DUE)")
        Integer offsetMinutes,

        @Schema(description = "Thời điểm nhắc đã chọn") Instant remindAt,

        @Schema(
                nullable = true,
                description = "Thời điểm sẽ gửi khi đang chờ; khác remindAt nếu bị hoãn vì giờ yên lặng"
                        + " hoặc đang chờ gửi lại")
        Instant scheduledAt,

        ReminderStatus status,

        @Schema(description = "Số lần gửi lỗi; > 0 khi đang chờ nghĩa là đang chờ gửi lại")
        int attemptCount,

        @Schema(nullable = true) Instant sentAt,

        @Schema(nullable = true, description = "Lý do không gửi được (khi status = FAILED)")
        FailureReason failureReason,

        Instant createdAt) {

    public enum FailureReason {
        /** Người dùng chưa kết nối kênh nhận thông báo nào (ví dụ Telegram). */
        NO_CHANNEL,
        /** Gửi lỗi sau nhiều lần thử. */
        DELIVERY_FAILED
    }
}
