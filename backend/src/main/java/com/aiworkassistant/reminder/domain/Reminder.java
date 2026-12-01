package com.aiworkassistant.reminder.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

/**
 * Lời nhắc của một task; bảng {@code reminders} đồng thời là hàng đợi gửi (docs/Architecture.md §4.1).
 *
 * <p>Sau khi lưu, trạng thái chỉ đổi bằng câu UPDATE có điều kiện trạng thái ({@code ReminderRepository},
 * {@code ReminderDispatcher}) để không ghi đè thay đổi của job gửi đang chạy song song. Cột {@code channel} chưa
 * dùng: lời nhắc được gửi tới mọi kênh đang bật của người dùng.
 */
@Entity
@Table(name = "reminders")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Reminder {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "task_id", nullable = false, updatable = false)
    private UUID taskId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private ReminderType type;

    @Column(name = "offset_minutes", updatable = false)
    private Integer offsetMinutes;

    /** Thời điểm nhắc người dùng chọn (UTC). */
    @Column(name = "remind_at", nullable = false)
    private Instant remindAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReminderStatus status;

    /** Lần gửi kế tiếp: bằng remindAt, hoặc cuối giờ yên lặng, hoặc lịch thử lại. */
    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static Reminder beforeDue(
            UUID taskId, UUID userId, int offsetMinutes, Instant remindAt, Instant firstAttemptAt) {
        Reminder reminder = pending(taskId, userId, ReminderType.BEFORE_DUE, remindAt, firstAttemptAt);
        reminder.offsetMinutes = offsetMinutes;
        return reminder;
    }

    public static Reminder absolute(UUID taskId, UUID userId, Instant remindAt, Instant firstAttemptAt) {
        return pending(taskId, userId, ReminderType.ABSOLUTE, remindAt, firstAttemptAt);
    }

    private static Reminder pending(
            UUID taskId, UUID userId, ReminderType type, Instant remindAt, Instant firstAttemptAt) {
        Reminder reminder = new Reminder();
        reminder.taskId = taskId;
        reminder.userId = userId;
        reminder.type = type;
        reminder.remindAt = remindAt;
        reminder.status = ReminderStatus.PENDING;
        reminder.nextAttemptAt = firstAttemptAt;
        return reminder;
    }
}
