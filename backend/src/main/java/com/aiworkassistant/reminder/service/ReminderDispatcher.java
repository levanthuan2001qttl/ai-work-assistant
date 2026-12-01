package com.aiworkassistant.reminder.service;

import com.aiworkassistant.notification.api.NotificationMessage;
import com.aiworkassistant.notification.api.Notifier;
import com.aiworkassistant.reminder.config.ReminderDispatcherProperties;
import com.aiworkassistant.reminder.domain.ReminderSchedule;
import com.aiworkassistant.task.api.TaskLookup;
import com.aiworkassistant.task.api.TaskLookup.TaskRef;
import com.aiworkassistant.user.api.UserPreferences;
import com.aiworkassistant.user.api.UserPreferences.ReminderPreferences;
import io.micrometer.core.instrument.MeterRegistry;
import java.sql.Types;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Gửi lời nhắc đến hạn (docs/Architecture.md §4.1): nhận việc bằng {@code FOR UPDATE SKIP LOCKED} (chạy nhiều máy
 * chủ không gửi trùng), gửi ngoài transaction, rồi cập nhật kết quả có điều kiện {@code status = 'PROCESSING'}.
 *
 * <p>Mỗi câu lệnh SQL tự commit; không giữ kết nối DB trong lúc gọi ra ngoài.
 */
@Slf4j
@Component
public class ReminderDispatcher {

    static final String METRIC_DISPATCHED = "reminder.dispatched";
    static final String METRIC_LAG = "reminder.dispatch.lag";

    private final JdbcClient jdbc;
    private final TaskLookup tasks;
    private final UserPreferences preferences;
    private final Notifier notifier;
    private final Clock clock;
    private final ReminderDispatcherProperties properties;
    private final MeterRegistry meters;

    public ReminderDispatcher(
            JdbcClient jdbc,
            TaskLookup tasks,
            UserPreferences preferences,
            Notifier notifier,
            Clock clock,
            ReminderDispatcherProperties properties,
            MeterRegistry meters) {
        this.jdbc = jdbc;
        this.tasks = tasks;
        this.preferences = preferences;
        this.notifier = notifier;
        this.clock = clock;
        this.properties = properties;
        this.meters = meters;
    }

    /** Lời nhắc đã nhận để gửi. */
    record Claimed(UUID id, UUID taskId, UUID userId, Instant remindAt, int attemptCount) {}

    enum Outcome {
        SENT,
        NO_CHANNEL,
        RETRY,
        FAILED,
        DEFERRED,
        CANCELLED
    }

    /** Một lượt: nhận tối đa {@code batchSize} lời nhắc đến hạn và xử lý. Trả về số lời nhắc đã nhận. */
    public int dispatchDue() {
        List<Claimed> claimed = claim(clock.instant());
        for (Claimed reminder : claimed) {
            Outcome outcome = process(reminder);
            meters.counter(METRIC_DISPATCHED, "outcome", outcome.name().toLowerCase(Locale.ROOT))
                    .increment();
        }
        return claimed.size();
    }

    /** Đưa lời nhắc PROCESSING quá hạn khóa (máy chủ chết giữa chừng) về PENDING để gửi lại. */
    public int recoverStuck() {
        OffsetDateTime now = toDb(clock.instant());
        int recovered = jdbc.sql("""
                        UPDATE reminders
                        SET status = 'PENDING', locked_until = NULL, updated_at = :now
                        WHERE status = 'PROCESSING' AND locked_until < :now
                        """).param("now", now).update();
        if (recovered > 0) {
            log.warn("Recovered {} stuck reminder(s)", recovered);
        }
        return recovered;
    }

    List<Claimed> claim(Instant now) {
        return jdbc.sql("""
                        UPDATE reminders r
                        SET status = 'PROCESSING', locked_until = :lockedUntil, updated_at = :now
                        WHERE r.id IN (
                            SELECT id FROM reminders
                            WHERE status = 'PENDING' AND next_attempt_at <= :now
                            ORDER BY next_attempt_at
                            LIMIT :limit
                            FOR UPDATE SKIP LOCKED)
                        RETURNING r.id, r.task_id, r.user_id, r.remind_at, r.attempt_count
                        """)
                .param("now", toDb(now))
                .param("lockedUntil", toDb(now.plus(properties.lockDuration())))
                .param("limit", properties.batchSize())
                .query((rs, row) -> new Claimed(
                        rs.getObject("id", UUID.class),
                        rs.getObject("task_id", UUID.class),
                        rs.getObject("user_id", UUID.class),
                        rs.getObject("remind_at", OffsetDateTime.class).toInstant(),
                        rs.getInt("attempt_count")))
                .list();
    }

    Outcome process(Claimed reminder) {
        try {
            Optional<TaskRef> task = tasks.findById(reminder.taskId()).filter(TaskRef::open);
            Optional<ReminderPreferences> prefs = preferences.reminderPreferences(reminder.userId());
            if (task.isEmpty() || prefs.isEmpty()) {
                // Task đã đóng/xóa hoặc tài khoản không còn hoạt động
                return finish(reminder.id(), "CANCELLED", null, null, Outcome.CANCELLED);
            }
            Instant now = clock.instant();
            Optional<Instant> quietEnd = ReminderSchedule.quietHoursEnd(
                    now,
                    prefs.get().zone(),
                    prefs.get().quietHoursStart(),
                    prefs.get().quietHoursEnd());
            if (quietEnd.isPresent()) {
                return reschedule(reminder.id(), quietEnd.get(), reminder.attemptCount(), null, Outcome.DEFERRED);
            }

            Notifier.Result result = notifier.deliver(reminder.userId(), message(reminder, task.get(), prefs.get()));
            return switch (result.outcome()) {
                case DELIVERED -> {
                    meters.timer(METRIC_LAG).record(Duration.between(reminder.remindAt(), clock.instant()));
                    yield finish(reminder.id(), "SENT", clock.instant(), null, Outcome.SENT);
                }
                case NO_CHANNEL -> finish(reminder.id(), "FAILED", null, result.error(), Outcome.NO_CHANNEL);
                case FAILED -> retryOrFail(reminder, result.error());
            };
        } catch (RuntimeException ex) {
            log.error("Dispatching reminder {} failed", reminder.id(), ex);
            return retryOrFail(reminder, ex.getClass().getSimpleName() + ": " + ex.getMessage());
        }
    }

    private Outcome retryOrFail(Claimed reminder, String error) {
        int failedAttempts = reminder.attemptCount() + 1;
        Optional<Instant> retryAt = ReminderSchedule.retryAt(failedAttempts, clock.instant());
        if (retryAt.isPresent()) {
            return reschedule(reminder.id(), retryAt.get(), failedAttempts, error, Outcome.RETRY);
        }
        return finish(reminder.id(), "FAILED", null, error, failedAttempts, Outcome.FAILED);
    }

    private Outcome finish(UUID id, String status, Instant sentAt, String error, Outcome outcome) {
        return finish(id, status, sentAt, error, null, outcome);
    }

    /** Kết thúc lời nhắc; {@code attempts} null = giữ nguyên số lần thử. */
    private Outcome finish(UUID id, String status, Instant sentAt, String error, Integer attempts, Outcome outcome) {
        jdbc.sql("""
                        UPDATE reminders
                        SET status = :status, sent_at = :sentAt, last_error = :error, locked_until = NULL,
                            attempt_count = COALESCE(:attempts, attempt_count), updated_at = :now
                        WHERE id = :id AND status = 'PROCESSING'
                        """)
                .param("status", status)
                .param("sentAt", sentAt == null ? null : toDb(sentAt), Types.TIMESTAMP_WITH_TIMEZONE)
                .param("error", truncate(error), Types.VARCHAR)
                .param("attempts", attempts, Types.INTEGER)
                .param("now", toDb(clock.instant()))
                .param("id", id)
                .update();
        return outcome;
    }

    private Outcome reschedule(UUID id, Instant nextAttemptAt, int attempts, String error, Outcome outcome) {
        jdbc.sql("""
                        UPDATE reminders
                        SET status = 'PENDING', next_attempt_at = :next, attempt_count = :attempts,
                            last_error = :error, locked_until = NULL, updated_at = :now
                        WHERE id = :id AND status = 'PROCESSING'
                        """)
                .param("next", toDb(nextAttemptAt))
                .param("attempts", attempts)
                .param("error", truncate(error), Types.VARCHAR)
                .param("now", toDb(clock.instant()))
                .param("id", id)
                .update();
        return outcome;
    }

    private static NotificationMessage.TaskReminder message(Claimed reminder, TaskRef task, ReminderPreferences prefs) {
        return new NotificationMessage.TaskReminder(
                reminder.id(), task.id(), task.title(), task.dueAt(), task.priority(), prefs.zone(), prefs.locale());
    }

    private static OffsetDateTime toDb(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    private static String truncate(String error) {
        if (error == null) return null;
        return error.length() <= 500 ? error : error.substring(0, 500);
    }
}
