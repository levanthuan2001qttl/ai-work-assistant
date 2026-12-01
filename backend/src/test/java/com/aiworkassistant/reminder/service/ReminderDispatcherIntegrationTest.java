package com.aiworkassistant.reminder.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aiworkassistant.notification.api.NotificationMessage;
import com.aiworkassistant.notification.domain.NotificationChannel;
import com.aiworkassistant.notification.domain.NotificationChannelType;
import com.aiworkassistant.notification.domain.NotificationLog;
import com.aiworkassistant.notification.repository.NotificationChannelRepository;
import com.aiworkassistant.notification.repository.NotificationLogRepository;
import com.aiworkassistant.reminder.domain.Reminder;
import com.aiworkassistant.reminder.domain.ReminderStatus;
import com.aiworkassistant.reminder.repository.ReminderRepository;
import com.aiworkassistant.support.AuthFlow;
import com.aiworkassistant.support.AuthFlow.Session;
import com.aiworkassistant.support.FakeNotificationSender;
import com.aiworkassistant.support.IntegrationTest;
import com.aiworkassistant.support.MutableClock;
import com.aiworkassistant.support.TaskApi;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Job gửi lời nhắc (docs/Architecture.md §4.1) với kênh gửi giả. Thời điểm gốc: 2027-02-01 10:00 giờ Việt Nam
 * (03:00 UTC). Mỗi test bắt đầu với hàng đợi trống (lời nhắc còn lại của test khác bị hủy).
 */
@IntegrationTest
class ReminderDispatcherIntegrationTest {

    static final Instant NOW = Instant.parse("2027-02-01T03:00:00Z");

    @Autowired
    MockMvc mvc;

    @Autowired
    MutableClock clock;

    @Autowired
    ReminderDispatcher dispatcher;

    @Autowired
    ReminderRepository reminders;

    @Autowired
    NotificationChannelRepository channels;

    @Autowired
    NotificationLogRepository logs;

    @Autowired
    FakeNotificationSender sender;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    MeterRegistry meters;

    Session session;
    TaskApi api;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.sql("UPDATE reminders SET status = 'CANCELLED' WHERE status IN ('PENDING', 'PROCESSING')")
                .update();
        session = AuthFlow.register(mvc);
        api = new TaskApi(mvc, session);
        clock.fixAt(NOW);
    }

    @AfterEach
    void tearDown() {
        clock.reset();
        sender.reset();
    }

    private UUID userId() {
        return UUID.fromString(session.userId());
    }

    private void linkChannel() {
        channels.save(NotificationChannel.link(userId(), NotificationChannelType.EMAIL, session.email(), "Email", NOW));
    }

    /** Task có một lời nhắc cố định lúc {@code remindAt}; trả về id lời nhắc. */
    private UUID reminderAt(Instant remindAt) throws Exception {
        String taskId = api.task("""
                {"title":"Nộp báo cáo","priority":"HIGH","dueAt":"%s","reminders":[{"type":"ABSOLUTE","remindAt":"%s"}]}
                """.formatted(remindAt.plus(Duration.ofHours(2)), remindAt));
        return reminders
                .findByTaskIdOrderByRemindAtAscIdAsc(UUID.fromString(taskId))
                .getFirst()
                .getId();
    }

    private Reminder reload(UUID id) {
        return reminders.findById(id).orElseThrow();
    }

    /** Chạy job cho tới khi không còn lời nhắc đến hạn. */
    private void drain() {
        while (dispatcher.dispatchDue() > 0) {
            // tiếp tục
        }
    }

    private void advanceTo(Instant instant) {
        clock.fixAt(instant);
    }

    @Test
    void shouldSendDueReminderOnceAndLogIt() throws Exception {
        linkChannel();
        UUID id = reminderAt(NOW.plus(Duration.ofMinutes(30)));
        double sentBefore = meters.counter(ReminderDispatcher.METRIC_DISPATCHED, "outcome", "sent")
                .count();

        drain();
        assertThat(sender.sentTo(session.email())).isEmpty();
        assertThat(reload(id).getStatus()).isEqualTo(ReminderStatus.PENDING);

        Instant due = NOW.plus(Duration.ofMinutes(31));
        advanceTo(due);
        drain();
        drain();

        Reminder sent = reload(id);
        assertThat(sent.getStatus()).isEqualTo(ReminderStatus.SENT);
        assertThat(sent.getSentAt()).isEqualTo(due);
        assertThat(sent.getLockedUntil()).isNull();
        assertThat(sender.sentTo(session.email())).singleElement().satisfies(delivery -> {
            NotificationMessage.TaskReminder message = (NotificationMessage.TaskReminder) delivery.message();
            assertThat(message.reminderId()).isEqualTo(id);
            assertThat(message.taskTitle()).isEqualTo("Nộp báo cáo");
            assertThat(message.priority()).isEqualTo("HIGH");
            assertThat(message.dueAt()).isEqualTo(NOW.plus(Duration.ofMinutes(150)));
            assertThat(message.zone()).isEqualTo(ZoneId.of("Asia/Ho_Chi_Minh"));
            assertThat(message.locale()).isEqualTo("vi");
            assertThat(message.eventType()).isEqualTo("TASK_REMINDER");
        });
        assertThat(logs.findByReferenceIdOrderByCreatedAtAsc(id))
                .singleElement()
                .satisfies(log -> {
                    assertThat(log.getStatus()).isEqualTo(NotificationLog.Status.SENT);
                    assertThat(log.getChannel()).isEqualTo(NotificationChannelType.EMAIL);
                    assertThat(log.getProviderMessageId()).startsWith("fake-");
                });
        assertThat(meters.counter(ReminderDispatcher.METRIC_DISPATCHED, "outcome", "sent")
                        .count())
                .isEqualTo(sentBefore + 1);
        api.reminders(reload(id).getTaskId().toString())
                .andExpect(jsonPath("$[0].status").value("SENT"))
                .andExpect(jsonPath("$[0].scheduledAt").doesNotExist());
    }

    @Test
    void shouldFailWithoutRetryWhenUserHasNoChannel() throws Exception {
        UUID id = reminderAt(NOW.plus(Duration.ofMinutes(5)));

        advanceTo(NOW.plus(Duration.ofMinutes(5)));
        drain();

        Reminder failed = reload(id);
        assertThat(failed.getStatus()).isEqualTo(ReminderStatus.FAILED);
        assertThat(failed.getLastError()).isEqualTo("NO_CHANNEL");
        assertThat(failed.getAttemptCount()).isZero();
        api.reminders(failed.getTaskId().toString())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].failureReason").value("NO_CHANNEL"));
    }

    @Test
    void shouldRetryWithBackoffThenGiveUp() throws Exception {
        linkChannel();
        UUID id = reminderAt(NOW.plus(Duration.ofMinutes(5)));
        sender.failNext(4);

        Instant at = NOW.plus(Duration.ofMinutes(5));
        int attempt = 0;
        for (Duration wait : List.of(Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(15))) {
            advanceTo(at);
            drain();
            attempt++;
            Reminder retrying = reload(id);
            assertThat(retrying.getStatus()).isEqualTo(ReminderStatus.PENDING);
            assertThat(retrying.getAttemptCount()).isEqualTo(attempt);
            assertThat(retrying.getNextAttemptAt()).isEqualTo(at.plus(wait));
            assertThat(retrying.getLastError()).contains("Mail server unavailable");
            api.reminders(retrying.getTaskId().toString())
                    .andExpect(jsonPath("$[0].status").value("PENDING"))
                    .andExpect(jsonPath("$[0].attemptCount").value(attempt))
                    .andExpect(jsonPath("$[0].scheduledAt").value(at.plus(wait).toString()));
            at = at.plus(wait);
        }

        advanceTo(at);
        drain();

        Reminder failed = reload(id);
        assertThat(failed.getStatus()).isEqualTo(ReminderStatus.FAILED);
        assertThat(failed.getAttemptCount()).isEqualTo(4);
        assertThat(logs.findByReferenceIdOrderByCreatedAtAsc(id))
                .hasSize(4)
                .extracting(NotificationLog::getStatus)
                .containsOnly(NotificationLog.Status.FAILED);
        api.reminders(failed.getTaskId().toString())
                .andExpect(jsonPath("$[0].failureReason").value("DELIVERY_FAILED"));
    }

    @Test
    void shouldSucceedOnRetry() throws Exception {
        linkChannel();
        UUID id = reminderAt(NOW.plus(Duration.ofMinutes(5)));
        sender.failNext(1);

        advanceTo(NOW.plus(Duration.ofMinutes(5)));
        drain();
        assertThat(reload(id).getStatus()).isEqualTo(ReminderStatus.PENDING);

        advanceTo(NOW.plus(Duration.ofMinutes(6)));
        drain();

        assertThat(reload(id).getStatus()).isEqualTo(ReminderStatus.SENT);
        assertThat(sender.sentTo(session.email())).hasSize(1);
    }

    @Test
    void shouldCancelWhenTaskNoLongerOpen() throws Exception {
        linkChannel();
        UUID id = reminderAt(NOW.plus(Duration.ofMinutes(5)));
        // Đóng task trực tiếp trong DB (bỏ qua sự kiện) để kiểm tra bước kiểm tra lại của job
        jdbc.sql("UPDATE tasks SET status = 'DONE', completed_at = :now WHERE id = :id")
                .param("now", NOW.atOffset(java.time.ZoneOffset.UTC))
                .param("id", reload(id).getTaskId())
                .update();

        advanceTo(NOW.plus(Duration.ofMinutes(5)));
        drain();

        assertThat(reload(id).getStatus()).isEqualTo(ReminderStatus.CANCELLED);
        assertThat(sender.sentTo(session.email())).isEmpty();
    }

    @Test
    void shouldDeferUntilQuietHoursEnd() throws Exception {
        linkChannel();
        UUID id = reminderAt(Instant.parse("2027-02-01T14:00:00Z")); // 21:00 giờ Việt Nam
        api.quietHours("20:00", "07:00"); // cài sau khi tạo lời nhắc

        advanceTo(Instant.parse("2027-02-01T14:01:00Z"));
        drain();

        Reminder deferred = reload(id);
        assertThat(deferred.getStatus()).isEqualTo(ReminderStatus.PENDING);
        assertThat(deferred.getNextAttemptAt()).isEqualTo(Instant.parse("2027-02-02T00:00:00Z")); // 07:00
        assertThat(deferred.getAttemptCount()).isZero();
        assertThat(sender.sentTo(session.email())).isEmpty();

        advanceTo(Instant.parse("2027-02-02T00:00:00Z"));
        drain();
        assertThat(reload(id).getStatus()).isEqualTo(ReminderStatus.SENT);
    }

    @Test
    void shouldRecoverRemindersStuckInProcessing() throws Exception {
        linkChannel();
        UUID id = reminderAt(NOW.plus(Duration.ofMinutes(5)));
        Instant due = NOW.plus(Duration.ofMinutes(5));

        // Máy chủ nhận việc rồi chết trước khi gửi
        assertThat(dispatcher.claim(due))
                .extracting(ReminderDispatcher.Claimed::id)
                .contains(id);
        assertThat(reload(id).getStatus()).isEqualTo(ReminderStatus.PROCESSING);
        assertThat(reload(id).getLockedUntil()).isEqualTo(due.plus(Duration.ofMinutes(5)));

        advanceTo(due.plus(Duration.ofMinutes(1)));
        assertThat(dispatcher.recoverStuck()).isZero();
        drain();
        assertThat(reload(id).getStatus()).isEqualTo(ReminderStatus.PROCESSING);

        advanceTo(due.plus(Duration.ofMinutes(6)));
        assertThat(dispatcher.recoverStuck()).isEqualTo(1);
        drain();

        assertThat(reload(id).getStatus()).isEqualTo(ReminderStatus.SENT);
        assertThat(sender.sentTo(session.email())).hasSize(1);
    }

    @Test
    void shouldNotSendTwiceWhenWorkersRunInParallel() throws Exception {
        linkChannel();
        List<UUID> ids = new ArrayList<>();
        for (int task = 0; task < 4; task++) {
            String taskId = api.task("{\"title\":\"Việc %d\",\"reminders\":[]}".formatted(task));
            for (int i = 1; i <= 5; i++) {
                ids.add(UUID.fromString(api.reminder(
                        taskId,
                        "{\"type\":\"ABSOLUTE\",\"remindAt\":\"%s\"}"
                                .formatted(NOW.plus(Duration.ofMinutes(i)).plusSeconds(task)))));
            }
        }
        advanceTo(NOW.plus(Duration.ofHours(1)));

        int workers = 4;
        CountDownLatch start = new CountDownLatch(1);
        List<Callable<Integer>> jobs = new ArrayList<>();
        for (int w = 0; w < workers; w++) {
            jobs.add(() -> {
                start.await();
                int total = 0;
                for (int claimed = dispatcher.dispatchDue(); claimed > 0; claimed = dispatcher.dispatchDue()) {
                    total += claimed;
                }
                return total;
            });
        }
        int claimedTotal = 0;
        try (ExecutorService pool = Executors.newFixedThreadPool(workers)) {
            List<Future<Integer>> results = new ArrayList<>();
            for (Callable<Integer> job : jobs) {
                results.add(pool.submit(job));
            }
            start.countDown();
            for (Future<Integer> result : results) {
                claimedTotal += result.get();
            }
        }

        assertThat(claimedTotal).isEqualTo(ids.size());
        assertThat(sender.sentTo(session.email()))
                .extracting(delivery -> delivery.message().referenceId())
                .containsExactlyInAnyOrderElementsOf(ids);
        assertThat(ids).allSatisfy(id -> assertThat(reload(id).getStatus()).isEqualTo(ReminderStatus.SENT));
    }
}
