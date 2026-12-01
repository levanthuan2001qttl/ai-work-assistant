package com.aiworkassistant.reminder.repository;

import com.aiworkassistant.reminder.domain.Reminder;
import com.aiworkassistant.reminder.domain.ReminderStatus;
import com.aiworkassistant.reminder.domain.ReminderType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/**
 * Đổi trạng thái bằng UPDATE/DELETE có điều kiện {@code status = PENDING}: lời nhắc đang được job gửi
 * ({@code PROCESSING}) không bị ghi đè.
 */
public interface ReminderRepository extends JpaRepository<Reminder, UUID> {

    List<Reminder> findByTaskIdOrderByRemindAtAscIdAsc(UUID taskId);

    Optional<Reminder> findByIdAndTaskId(UUID id, UUID taskId);

    long countByTaskIdAndStatus(UUID taskId, ReminderStatus status);

    List<Reminder> findByTaskIdAndTypeAndStatus(UUID taskId, ReminderType type, ReminderStatus status);

    @Transactional
    @Modifying(flushAutomatically = true)
    @Query("delete from Reminder r where r.id = :id and r.status = :status")
    int deleteByIdAndStatus(@Param("id") UUID id, @Param("status") ReminderStatus status);

    @Transactional
    @Modifying(flushAutomatically = true)
    @Query("""
            update Reminder r set r.status = :to, r.lockedUntil = null, r.updatedAt = :now
            where r.taskId = :taskId and r.status = :from
            """)
    int changeStatusOfTask(
            @Param("taskId") UUID taskId,
            @Param("from") ReminderStatus from,
            @Param("to") ReminderStatus to,
            @Param("now") Instant now);

    @Transactional
    @Modifying(flushAutomatically = true)
    @Query("""
            update Reminder r set r.status = :to, r.lockedUntil = null, r.updatedAt = :now
            where r.id = :id and r.status = :from
            """)
    int changeStatus(
            @Param("id") UUID id,
            @Param("from") ReminderStatus from,
            @Param("to") ReminderStatus to,
            @Param("now") Instant now);

    @Transactional
    @Modifying(flushAutomatically = true)
    @Query("""
            update Reminder r
            set r.remindAt = :remindAt, r.nextAttemptAt = :nextAttemptAt, r.attemptCount = 0, r.lastError = null,
                r.updatedAt = :now
            where r.id = :id and r.status = com.aiworkassistant.reminder.domain.ReminderStatus.PENDING
            """)
    int reschedulePending(
            @Param("id") UUID id,
            @Param("remindAt") Instant remindAt,
            @Param("nextAttemptAt") Instant nextAttemptAt,
            @Param("now") Instant now);

    /** Hủy mọi lời nhắc chưa gửi của task. */
    default int cancelPendingOfTask(UUID taskId, Instant now) {
        return changeStatusOfTask(taskId, ReminderStatus.PENDING, ReminderStatus.CANCELLED, now);
    }

    default boolean cancelIfPending(UUID id, Instant now) {
        return changeStatus(id, ReminderStatus.PENDING, ReminderStatus.CANCELLED, now) == 1;
    }

    default boolean deleteIfPending(UUID id) {
        return deleteByIdAndStatus(id, ReminderStatus.PENDING) == 1;
    }
}
