package com.aiworkassistant.task.dto;

import com.aiworkassistant.task.api.ReminderInput;
import com.aiworkassistant.task.domain.TaskPriority;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.List;

/** {@code priority} bỏ trống = MEDIUM. Thời điểm gửi kèm offset, ví dụ {@code 2026-12-04T15:00:00+07:00}. */
public record CreateTaskRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 5000) String description,
        TaskPriority priority,
        OffsetDateTime dueAt,
        @Min(1) @Max(1440) Integer estimatedMinutes,

        @Schema(
                description = "Lời nhắc tạo cùng task. Bỏ trống (null) = lời nhắc mặc định theo cài đặt"
                        + " (nếu task có hạn); [] = không nhắc.",
                nullable = true)
        @Size(max = ReminderInput.MAX_PER_TASK)
        List<@Valid @NotNull ReminderInput> reminders) {}
