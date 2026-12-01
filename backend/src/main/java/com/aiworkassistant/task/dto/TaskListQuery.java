package com.aiworkassistant.task.dto;

import com.aiworkassistant.task.domain.TaskPriority;
import com.aiworkassistant.task.domain.TaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.List;

/** Tham số lọc/tìm/phân trang của GET /tasks (docs/API.md §3.3). */
public record TaskListQuery(
        @Schema(description = "Nhiều giá trị, phân tách bằng dấu phẩy", example = "TODO,IN_PROGRESS")
        List<TaskStatus> status,

        @Schema(example = "HIGH,URGENT") List<TaskPriority> priority,
        @Schema(description = "Hạn từ (bao gồm)") OffsetDateTime dueFrom,
        @Schema(description = "Hạn đến (không bao gồm)") OffsetDateTime dueTo,

        @Schema(description = "Chỉ task còn mở và đã quá hạn")
        Boolean overdue,

        @Schema(description = "Tìm trong tiêu đề, không phân biệt hoa thường") @Size(max = 200)
        String q,

        @Min(0) Integer page,
        @Min(1) @Max(100) Integer size,

        @Schema(example = "dueAt,asc", description = "Trường: dueAt, priority, createdAt, updatedAt; chiều: asc, desc")
        @Pattern(regexp = "(dueAt|priority|createdAt|updatedAt),(asc|desc)", message = "{validation.sort.invalid}")
        String sort) {

    public static final int DEFAULT_SIZE = 20;

    public TaskListQuery {
        status = status == null ? List.of() : List.copyOf(status);
        priority = priority == null ? List.of() : List.copyOf(priority);
        page = page == null ? 0 : page;
        size = size == null ? DEFAULT_SIZE : size;
        sort = sort == null || sort.isBlank() ? "dueAt,asc" : sort;
        q = q == null || q.isBlank() ? null : q.trim();
    }

    public String sortField() {
        return sort.substring(0, sort.indexOf(','));
    }

    public boolean ascending() {
        return sort.endsWith(",asc");
    }
}
