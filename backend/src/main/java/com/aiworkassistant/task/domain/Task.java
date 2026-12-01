package com.aiworkassistant.task.domain;

import com.aiworkassistant.common.exception.BusinessException;
import com.aiworkassistant.common.exception.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

/** Task (bảng {@code tasks}). Xóa mềm bằng {@code deletedAt}; sửa đồng thời được phát hiện qua {@code version}. */
@Entity
@Table(name = "tasks")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Task {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TaskStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TaskPriority priority;

    @Column(name = "due_at")
    private Instant dueAt;

    @Column(name = "start_at")
    private Instant startAt;

    @Column(name = "estimated_minutes")
    private Integer estimatedMinutes;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private TaskSource source;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static Task create(
            UUID userId,
            String title,
            String description,
            TaskPriority priority,
            Instant dueAt,
            Integer estimatedMinutes,
            TaskSource source) {
        Task task = new Task();
        task.userId = userId;
        task.status = TaskStatus.TODO;
        task.source = source;
        task.update(title, description, priority, dueAt, estimatedMinutes);
        return task;
    }

    public void update(
            String title, String description, TaskPriority priority, Instant dueAt, Integer estimatedMinutes) {
        this.title = title.trim();
        this.description = description == null || description.isBlank() ? null : description.strip();
        this.priority = priority != null ? priority : TaskPriority.MEDIUM;
        this.dueAt = dueAt;
        this.estimatedMinutes = estimatedMinutes;
    }

    /**
     * Đổi trạng thái theo quy tắc. Đổi sang chính trạng thái hiện tại thì không làm gì.
     *
     * @throws BusinessException INVALID_STATUS_TRANSITION
     */
    public void changeStatus(TaskStatus target, Instant now) {
        if (status == target) {
            return;
        }
        if (!status.canTransitionTo(target)) {
            throw new BusinessException(ErrorCode.INVALID_STATUS_TRANSITION);
        }
        if (target == TaskStatus.IN_PROGRESS && startedAt == null) {
            startedAt = now;
        }
        completedAt = target == TaskStatus.DONE ? now : null;
        status = target;
    }

    public void softDelete(Instant now) {
        this.deletedAt = now;
    }

    /** Quá hạn: còn mở và đã qua hạn. */
    public boolean isOverdue(Instant now) {
        return dueAt != null && status.isOpen() && dueAt.isBefore(now);
    }
}
