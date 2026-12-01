package com.aiworkassistant.reminder.service;

import com.aiworkassistant.common.exception.BusinessException;
import com.aiworkassistant.common.exception.ErrorCode;
import com.aiworkassistant.common.exception.FieldValidationException;
import com.aiworkassistant.common.exception.NotFoundException;
import com.aiworkassistant.reminder.domain.Reminder;
import com.aiworkassistant.reminder.domain.ReminderSchedule;
import com.aiworkassistant.reminder.domain.ReminderStatus;
import com.aiworkassistant.reminder.domain.ReminderType;
import com.aiworkassistant.reminder.dto.ReminderResponse;
import com.aiworkassistant.reminder.mapper.ReminderMapper;
import com.aiworkassistant.reminder.repository.ReminderRepository;
import com.aiworkassistant.task.api.ReminderInput;
import com.aiworkassistant.task.api.TaskEvents;
import com.aiworkassistant.task.api.TaskLookup;
import com.aiworkassistant.task.api.TaskLookup.TaskRef;
import com.aiworkassistant.user.api.UserPreferences;
import com.aiworkassistant.user.api.UserPreferences.ReminderPreferences;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Quản lý lời nhắc của task (FR-REM-01 → 03). Lắng nghe sự kiện của module task trong cùng transaction: lời nhắc
 * gửi kèm khi tạo task không hợp lệ thì task cũng không được tạo.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReminderService {

    private final ReminderRepository reminders;
    private final ReminderMapper mapper;
    private final TaskLookup tasks;
    private final UserPreferences preferences;
    private final Clock clock;

    public List<ReminderResponse> list(UUID userId, UUID taskId) {
        requireTask(userId, taskId);
        return reminders.findByTaskIdOrderByRemindAtAscIdAsc(taskId).stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional
    public ReminderResponse add(UUID userId, UUID taskId, ReminderInput input) {
        TaskRef task = requireTask(userId, taskId);
        if (!task.open()) {
            throw new BusinessException(ErrorCode.TASK_CLOSED);
        }
        if (reminders.countByTaskIdAndStatus(taskId, ReminderStatus.PENDING) >= ReminderInput.MAX_PER_TASK) {
            throw new BusinessException(ErrorCode.REMINDER_LIMIT_EXCEEDED);
        }
        Reminder reminder = build(task.id(), userId, task.dueAt(), input, "", clock.instant(), loadPreferences(userId));
        return mapper.toResponse(reminders.saveAndFlush(reminder));
    }

    /** Chỉ xóa được lời nhắc đang chờ gửi. */
    @Transactional
    public void delete(UUID userId, UUID taskId, UUID reminderId) {
        requireTask(userId, taskId);
        reminders.findByIdAndTaskId(reminderId, taskId).orElseThrow(NotFoundException::new);
        if (!reminders.deleteIfPending(reminderId)) {
            throw new BusinessException(ErrorCode.REMINDER_NOT_PENDING);
        }
    }

    @EventListener
    @Transactional
    public void onTaskCreated(TaskEvents.TaskCreated event) {
        Instant now = clock.instant();
        ReminderPreferences prefs = loadPreferences(event.userId());
        if (event.reminders() == null) {
            createDefault(event, prefs, now);
            return;
        }
        for (int i = 0; i < event.reminders().size(); i++) {
            String field = "reminders[" + i + "].";
            reminders.save(build(
                    event.taskId(),
                    event.userId(),
                    event.dueAt(),
                    event.reminders().get(i),
                    field,
                    now,
                    prefs));
        }
    }

    /**
     * Hạn đổi: tính lại lời nhắc trước hạn đang chờ. Bỏ hạn, hoặc thời điểm mới đã qua, thì hủy lời nhắc đó.
     * Lời nhắc theo thời điểm cố định giữ nguyên.
     */
    @EventListener
    @Transactional
    public void onTaskDueChanged(TaskEvents.TaskDueChanged event) {
        Instant now = clock.instant();
        ReminderPreferences prefs = loadPreferences(event.userId());
        List<Reminder> pending =
                reminders.findByTaskIdAndTypeAndStatus(event.taskId(), ReminderType.BEFORE_DUE, ReminderStatus.PENDING);
        for (Reminder reminder : pending) {
            Instant remindAt =
                    event.dueAt() == null ? null : event.dueAt().minus(Duration.ofMinutes(reminder.getOffsetMinutes()));
            if (remindAt == null || !remindAt.isAfter(now)) {
                reminders.cancelIfPending(reminder.getId(), now);
            } else {
                reminders.reschedulePending(reminder.getId(), remindAt, firstAttempt(remindAt, prefs), now);
            }
        }
    }

    @EventListener
    @Transactional
    public void onTaskClosed(TaskEvents.TaskClosed event) {
        reminders.cancelPendingOfTask(event.taskId(), clock.instant());
    }

    /** FR-REM-02: task có hạn và người dùng có cài nhắc mặc định. Thời điểm đã qua thì bỏ qua, không báo lỗi. */
    private void createDefault(TaskEvents.TaskCreated event, ReminderPreferences prefs, Instant now) {
        Integer minutes = prefs.defaultReminderMinutes();
        if (event.dueAt() == null || minutes == null) {
            return;
        }
        Instant remindAt = event.dueAt().minus(Duration.ofMinutes(minutes));
        if (remindAt.isAfter(now)) {
            reminders.save(Reminder.beforeDue(
                    event.taskId(), event.userId(), minutes, remindAt, firstAttempt(remindAt, prefs)));
        }
    }

    /** Kiểm tra và tạo lời nhắc; {@code fieldPrefix} để báo lỗi đúng trường (ví dụ {@code reminders[0].}). */
    private static Reminder build(
            UUID taskId,
            UUID userId,
            Instant dueAt,
            ReminderInput input,
            String fieldPrefix,
            Instant now,
            ReminderPreferences prefs) {
        return switch (input.type()) {
            case BEFORE_DUE -> {
                if (input.offsetMinutes() == null) {
                    throw new FieldValidationException(
                            fieldPrefix + "offsetMinutes", "validation.reminder.offset-required");
                }
                if (dueAt == null) {
                    throw new FieldValidationException(fieldPrefix + "type", "validation.reminder.no-due");
                }
                Instant remindAt = dueAt.minus(Duration.ofMinutes(input.offsetMinutes()));
                requireFuture(remindAt, now, fieldPrefix + "offsetMinutes");
                yield Reminder.beforeDue(
                        taskId, userId, input.offsetMinutes(), remindAt, firstAttempt(remindAt, prefs));
            }
            case ABSOLUTE -> {
                if (input.remindAt() == null) {
                    throw new FieldValidationException(
                            fieldPrefix + "remindAt", "validation.reminder.remind-at-required");
                }
                Instant remindAt = input.remindAt().toInstant();
                requireFuture(remindAt, now, fieldPrefix + "remindAt");
                yield Reminder.absolute(taskId, userId, remindAt, firstAttempt(remindAt, prefs));
            }
        };
    }

    private static void requireFuture(Instant remindAt, Instant now, String field) {
        if (!remindAt.isAfter(now)) {
            throw new FieldValidationException(field, "validation.reminder.past");
        }
    }

    private static Instant firstAttempt(Instant remindAt, ReminderPreferences prefs) {
        return ReminderSchedule.deliveryTime(remindAt, prefs.zone(), prefs.quietHoursStart(), prefs.quietHoursEnd());
    }

    private TaskRef requireTask(UUID userId, UUID taskId) {
        return tasks.findForUser(userId, taskId).orElseThrow(NotFoundException::new);
    }

    private ReminderPreferences loadPreferences(UUID userId) {
        // Người dùng đang đăng nhập luôn có cài đặt; giá trị dự phòng chỉ để an toàn.
        return preferences
                .reminderPreferences(userId)
                .orElseGet(() -> new ReminderPreferences(ZoneOffset.UTC, null, null, null, null));
    }
}
