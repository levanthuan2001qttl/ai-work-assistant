package com.aiworkassistant.task.dto;

import com.aiworkassistant.task.domain.TaskPriority;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/**
 * Gửi đầy đủ các trường sửa được; trường null = xóa giá trị (ví dụ bỏ hạn). {@code version} lấy từ lần đọc trước,
 * lệch thì trả 409 VERSION_CONFLICT.
 */
public record UpdateTaskRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 5000) String description,
        @NotNull TaskPriority priority,
        OffsetDateTime dueAt,
        @Min(1) @Max(1440) Integer estimatedMinutes,
        @NotNull Long version) {}
