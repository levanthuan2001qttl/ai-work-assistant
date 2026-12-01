package com.aiworkassistant.task.dto;

import com.aiworkassistant.task.domain.TaskPriority;
import com.aiworkassistant.task.domain.TaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** Phần tử trong danh sách task (không có mô tả). */
public record TaskSummaryResponse(
        UUID id,
        String title,
        TaskStatus status,
        TaskPriority priority,
        @Schema(nullable = true) Instant dueAt,
        @Schema(nullable = true) Integer estimatedMinutes,
        @Schema(nullable = true) Instant completedAt,
        boolean overdue,
        long version,
        Instant createdAt,
        Instant updatedAt) {}
