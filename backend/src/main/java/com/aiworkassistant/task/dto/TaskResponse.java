package com.aiworkassistant.task.dto;

import com.aiworkassistant.task.domain.TaskPriority;
import com.aiworkassistant.task.domain.TaskSource;
import com.aiworkassistant.task.domain.TaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** Chi tiết task. Thời điểm trả về dạng UTC. */
public record TaskResponse(
        UUID id,
        String title,
        @Schema(nullable = true) String description,
        TaskStatus status,
        TaskPriority priority,
        @Schema(nullable = true) Instant dueAt,
        @Schema(nullable = true) Instant startAt,
        @Schema(nullable = true) Integer estimatedMinutes,
        @Schema(nullable = true) Instant startedAt,
        @Schema(nullable = true) Instant completedAt,
        @Schema(description = "Còn mở và đã qua hạn") boolean overdue,
        TaskSource source,
        long version,
        Instant createdAt,
        Instant updatedAt) {}
