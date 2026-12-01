package com.aiworkassistant.task.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;

/**
 * Lời nhắc gửi lên khi tạo task hoặc thêm vào task (POST /tasks/{id}/reminders). Đặt ở module task để module
 * reminder chỉ phụ thuộc một chiều vào task (qua sự kiện {@link TaskEvents.TaskCreated}).
 *
 * <p>{@code BEFORE_DUE} cần {@code offsetMinutes}, {@code ABSOLUTE} cần {@code remindAt} (kiểm tra ở module reminder).
 */
@Schema(description = "BEFORE_DUE: nhắc trước hạn offsetMinutes phút. ABSOLUTE: nhắc đúng thời điểm remindAt.")
public record ReminderInput(
        @NotNull Type type,
        @Min(1) @Max(MAX_OFFSET_MINUTES) Integer offsetMinutes,
        @Schema(example = "2026-12-04T09:00:00+07:00") OffsetDateTime remindAt) {

    /** Nhắc trước hạn tối đa 7 ngày. */
    public static final int MAX_OFFSET_MINUTES = 10_080;

    /** Số lời nhắc tối đa của một task (FR-REM-01). */
    public static final int MAX_PER_TASK = 5;

    public enum Type {
        BEFORE_DUE,
        ABSOLUTE
    }

    public static ReminderInput beforeDue(int offsetMinutes) {
        return new ReminderInput(Type.BEFORE_DUE, offsetMinutes, null);
    }

    public static ReminderInput absolute(OffsetDateTime remindAt) {
        return new ReminderInput(Type.ABSOLUTE, null, remindAt);
    }
}
