package com.aiworkassistant.reminder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aiworkassistant.reminder.domain.Reminder;
import com.aiworkassistant.reminder.domain.ReminderStatus;
import com.aiworkassistant.reminder.repository.ReminderRepository;
import com.aiworkassistant.support.AuthFlow;
import com.aiworkassistant.support.IntegrationTest;
import com.aiworkassistant.support.MutableClock;
import com.aiworkassistant.support.TaskApi;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-REM-01 → 03, docs/API.md §3.4. Thời điểm cố định: 2027-01-11 10:00 giờ Việt Nam (03:00 UTC). Người dùng mới
 * có nhắc mặc định 30 phút trước hạn.
 */
@IntegrationTest
class ReminderIntegrationTest {

    static final Instant NOW = Instant.parse("2027-01-11T03:00:00Z");

    @Autowired
    MockMvc mvc;

    @Autowired
    MutableClock clock;

    @Autowired
    ReminderRepository reminderRepository;

    TaskApi api;

    @BeforeEach
    void setUp() throws Exception {
        api = new TaskApi(mvc, AuthFlow.register(mvc));
        clock.fixAt(NOW);
    }

    @AfterEach
    void resetClock() {
        clock.reset();
    }

    @Nested
    class CreateWithTask {

        @Test
        void shouldCreateDefaultReminderWhenOmitted() throws Exception {
            String id = api.task("""
                    {"title":"Gửi báo cáo","dueAt":"2027-01-11T12:00:00+07:00"}
                    """);

            api.reminders(id)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].taskId").value(id))
                    .andExpect(jsonPath("$[0].type").value("BEFORE_DUE"))
                    .andExpect(jsonPath("$[0].offsetMinutes").value(30))
                    .andExpect(jsonPath("$[0].remindAt").value("2027-01-11T04:30:00Z"))
                    .andExpect(jsonPath("$[0].scheduledAt").value("2027-01-11T04:30:00Z"))
                    .andExpect(jsonPath("$[0].status").value("PENDING"))
                    .andExpect(jsonPath("$[0].sentAt").value(nullValue()))
                    .andExpect(jsonPath("$[0].failureReason").value(nullValue()));
        }

        @Test
        void shouldSkipDefaultWithoutDueOrWhenTooLateOrWhenEmptyListGiven() throws Exception {
            String noDue = api.task("{\"title\":\"Không hạn\"}");
            String dueSoon = api.task("{\"title\":\"Sắp đến hạn\",\"dueAt\":\"2027-01-11T03:10:00Z\"}");
            String optedOut =
                    api.task("{\"title\":\"Không nhắc\",\"dueAt\":\"2027-01-12T03:00:00Z\",\"reminders\":[]}");

            for (String id : new String[] {noDue, dueSoon, optedOut}) {
                api.reminders(id).andExpect(jsonPath("$", hasSize(0)));
            }
        }

        @Test
        void shouldSkipDefaultWhenUserTurnedItOff() throws Exception {
            api.updateSettings("""
                            {"workStartTime":"08:30","workEndTime":"17:30","workDays":[1,2,3,4,5]}
                            """).andExpect(status().isOk());

            String id = api.task("{\"title\":\"A\",\"dueAt\":\"2027-01-12T03:00:00Z\"}");

            api.reminders(id).andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        void shouldCreateGivenRemindersSortedByTime() throws Exception {
            String id = api.task("""
                    {"title":"Họp","dueAt":"2027-01-12T03:00:00Z","reminders":[
                      {"type":"BEFORE_DUE","offsetMinutes":60},
                      {"type":"ABSOLUTE","remindAt":"2027-01-11T15:00:00+07:00"}]}
                    """);

            api.reminders(id)
                    .andExpect(jsonPath("$[*].type").value(contains("ABSOLUTE", "BEFORE_DUE")))
                    .andExpect(jsonPath("$[0].remindAt").value("2027-01-11T08:00:00Z"))
                    .andExpect(jsonPath("$[0].offsetMinutes").value(nullValue()))
                    .andExpect(jsonPath("$[1].remindAt").value("2027-01-12T02:00:00Z"));
        }

        @Test
        void shouldRejectInvalidRemindersWithoutCreatingTask() throws Exception {
            expectFieldError("""
                    {"title":"A","reminders":[{"type":"BEFORE_DUE","offsetMinutes":30}]}
                    """, "reminders[0].type");
            expectFieldError("""
                    {"title":"A","dueAt":"2027-01-12T03:00:00Z","reminders":[
                      {"type":"BEFORE_DUE","offsetMinutes":30},
                      {"type":"ABSOLUTE","remindAt":"2027-01-11T09:59:00+07:00"}]}
                    """, "reminders[1].remindAt");
            expectFieldError("""
                    {"title":"A","dueAt":"2027-01-12T03:00:00Z","reminders":[{"type":"BEFORE_DUE"}]}
                    """, "reminders[0].offsetMinutes");
            expectFieldError("""
                    {"title":"A","reminders":[{"type":"ABSOLUTE"}]}
                    """, "reminders[0].remindAt");
            expectFieldError("""
                    {"title":"A","dueAt":"2027-01-11T03:20:00Z","reminders":[{"type":"BEFORE_DUE","offsetMinutes":30}]}
                    """, "reminders[0].offsetMinutes");
            expectFieldError("""
                    {"title":"A","dueAt":"2027-01-12T03:00:00Z","reminders":[{"type":"BEFORE_DUE","offsetMinutes":0}]}
                    """, "reminders[0].offsetMinutes");
            String six = "{\"type\":\"BEFORE_DUE\",\"offsetMinutes\":10},".repeat(5)
                    + "{\"type\":\"BEFORE_DUE\",\"offsetMinutes\":10}";
            expectFieldError(
                    "{\"title\":\"A\",\"dueAt\":\"2027-01-12T03:00:00Z\",\"reminders\":[" + six + "]}", "reminders");

            mvc.perform(api.authed(get("/api/v1/tasks")))
                    .andExpect(jsonPath("$.totalItems").value(0));
        }

        private void expectFieldError(String json, String field) throws Exception {
            api.createTask(json)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.errors[*].field").value(contains(field)))
                    .andExpect(jsonPath("$.errors[0].message").isNotEmpty());
        }
    }

    @Nested
    class Manage {

        String taskId;

        @BeforeEach
        void createTask() throws Exception {
            taskId = api.task("{\"title\":\"Việc\",\"dueAt\":\"2027-01-12T03:00:00Z\",\"reminders\":[]}");
        }

        @Test
        void shouldAddBothTypes() throws Exception {
            api.addReminder(taskId, "{\"type\":\"ABSOLUTE\",\"remindAt\":\"2027-01-11T14:00:00+07:00\"}")
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.type").value("ABSOLUTE"))
                    .andExpect(jsonPath("$.remindAt").value("2027-01-11T07:00:00Z"))
                    .andExpect(jsonPath("$.status").value("PENDING"));
            api.addReminder(taskId, "{\"type\":\"BEFORE_DUE\",\"offsetMinutes\":1440}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("offsetMinutes"));
            api.addReminder(taskId, "{\"type\":\"BEFORE_DUE\",\"offsetMinutes\":120}")
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.remindAt").value("2027-01-12T01:00:00Z"));

            api.reminders(taskId).andExpect(jsonPath("$", hasSize(2)));
        }

        @Test
        void shouldValidateInput() throws Exception {
            api.addReminder(taskId, "{\"offsetMinutes\":10}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("type"));
            api.addReminder(taskId, "{\"type\":\"ABSOLUTE\",\"remindAt\":\"2027-01-11T02:59:00Z\"}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("remindAt"));

            String noDue = api.task("{\"title\":\"Không hạn\"}");
            api.addReminder(noDue, "{\"type\":\"BEFORE_DUE\",\"offsetMinutes\":10}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("type"));
        }

        @Test
        void shouldLimitPendingRemindersPerTask() throws Exception {
            for (int i = 1; i <= 5; i++) {
                api.reminder(taskId, "{\"type\":\"BEFORE_DUE\",\"offsetMinutes\":%d}".formatted(i * 10));
            }

            api.addReminder(taskId, "{\"type\":\"BEFORE_DUE\",\"offsetMinutes\":60}")
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("REMINDER_LIMIT_EXCEEDED"));
        }

        @Test
        void shouldDeleteOnlyPendingReminders() throws Exception {
            String reminderId = api.reminder(taskId, "{\"type\":\"BEFORE_DUE\",\"offsetMinutes\":10}");

            mvc.perform(api.authed(delete("/api/v1/tasks/%s/reminders/%s".formatted(taskId, reminderId))))
                    .andExpect(status().isNoContent());
            mvc.perform(api.authed(delete("/api/v1/tasks/%s/reminders/%s".formatted(taskId, reminderId))))
                    .andExpect(status().isNotFound());
            api.reminders(taskId).andExpect(jsonPath("$", hasSize(0)));

            String cancelled = api.reminder(taskId, "{\"type\":\"BEFORE_DUE\",\"offsetMinutes\":10}");
            api.changeStatus(taskId, "DONE").andExpect(status().isOk());
            mvc.perform(api.authed(delete("/api/v1/tasks/%s/reminders/%s".formatted(taskId, cancelled))))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("REMINDER_NOT_PENDING"));
        }

        @Test
        void shouldNotAddToClosedTask() throws Exception {
            api.changeStatus(taskId, "CANCELLED").andExpect(status().isOk());

            api.addReminder(taskId, "{\"type\":\"BEFORE_DUE\",\"offsetMinutes\":10}")
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("TASK_CLOSED"));
        }

        @Test
        void shouldHideRemindersOfOtherUsers() throws Exception {
            String reminderId = api.reminder(taskId, "{\"type\":\"BEFORE_DUE\",\"offsetMinutes\":10}");
            TaskApi other = new TaskApi(mvc, AuthFlow.register(mvc));
            String otherTask = other.task("{\"title\":\"Của người khác\",\"reminders\":[]}");

            other.reminders(taskId).andExpect(status().isNotFound());
            other.addReminder(taskId, "{\"type\":\"BEFORE_DUE\",\"offsetMinutes\":10}")
                    .andExpect(status().isNotFound());
            mvc.perform(other.authed(delete("/api/v1/tasks/%s/reminders/%s".formatted(taskId, reminderId))))
                    .andExpect(status().isNotFound());
            // Lời nhắc phải thuộc đúng task trong đường dẫn
            mvc.perform(other.authed(delete("/api/v1/tasks/%s/reminders/%s".formatted(otherTask, reminderId))))
                    .andExpect(status().isNotFound());
            api.reminders(taskId).andExpect(jsonPath("$", hasSize(1)));
        }
    }

    @Nested
    class FollowTaskChanges {

        String taskId;

        @BeforeEach
        void createTask() throws Exception {
            // Lời nhắc mặc định 04:30Z + một lời nhắc cố định 06:00Z
            taskId = api.task("{\"title\":\"Việc\",\"dueAt\":\"2027-01-11T05:00:00Z\"}");
            api.reminder(taskId, "{\"type\":\"ABSOLUTE\",\"remindAt\":\"2027-01-11T06:00:00Z\"}");
        }

        @Test
        void shouldRecalculateBeforeDueRemindersWhenDueChanges() throws Exception {
            api.changeDue(taskId, "2027-01-12T05:00:00Z").andExpect(status().isOk());

            api.reminders(taskId)
                    .andExpect(jsonPath("$[*].type").value(contains("ABSOLUTE", "BEFORE_DUE")))
                    .andExpect(jsonPath("$[0].remindAt").value("2027-01-11T06:00:00Z"))
                    .andExpect(jsonPath("$[1].remindAt").value("2027-01-12T04:30:00Z"))
                    .andExpect(jsonPath("$[1].scheduledAt").value("2027-01-12T04:30:00Z"))
                    .andExpect(jsonPath("$[*].status").value(everyItem(is("PENDING"))));
        }

        @Test
        void shouldCancelBeforeDueRemindersWhenDueRemovedOrTooClose() throws Exception {
            api.changeDue(taskId, null).andExpect(status().isOk());
            api.reminders(taskId)
                    .andExpect(jsonPath("$[?(@.type == 'BEFORE_DUE')].status").value(contains("CANCELLED")))
                    .andExpect(jsonPath("$[?(@.type == 'ABSOLUTE')].status").value(contains("PENDING")));

            String other = api.task("{\"title\":\"Khác\",\"dueAt\":\"2027-01-11T05:00:00Z\"}");
            api.changeDue(other, "2027-01-11T03:20:00Z").andExpect(status().isOk());
            api.reminders(other).andExpect(jsonPath("$[0].status").value("CANCELLED"));
        }

        @Test
        void shouldCancelPendingRemindersWhenTaskClosed() throws Exception {
            api.changeStatus(taskId, "DONE").andExpect(status().isOk());
            api.reminders(taskId).andExpect(jsonPath("$[*].status").value(everyItem(is("CANCELLED"))));

            // Mở lại không khôi phục lời nhắc đã hủy
            api.changeStatus(taskId, "TODO").andExpect(status().isOk());
            api.reminders(taskId).andExpect(jsonPath("$[*].status").value(everyItem(is("CANCELLED"))));
        }

        @Test
        void shouldCancelPendingRemindersWhenTaskDeleted() throws Exception {
            mvc.perform(api.authed(delete("/api/v1/tasks/" + taskId))).andExpect(status().isNoContent());

            api.reminders(taskId).andExpect(status().isNotFound());
            assertThat(reminderRepository.findByTaskIdOrderByRemindAtAscIdAsc(UUID.fromString(taskId)))
                    .extracting(Reminder::getStatus)
                    .containsOnly(ReminderStatus.CANCELLED);
        }
    }

    @Nested
    class QuietHours {

        @Test
        void shouldScheduleAfterQuietHours() throws Exception {
            api.quietHours("22:00", "07:00");

            String id = api.task("""
                    {"title":"Muộn","dueAt":"2027-01-12T12:00:00+07:00","reminders":[
                      {"type":"ABSOLUTE","remindAt":"2027-01-11T23:00:00+07:00"},
                      {"type":"ABSOLUTE","remindAt":"2027-01-11T21:00:00+07:00"}]}
                    """);

            api.reminders(id)
                    .andExpect(jsonPath("$[0].remindAt").value("2027-01-11T14:00:00Z"))
                    .andExpect(jsonPath("$[0].scheduledAt").value("2027-01-11T14:00:00Z"))
                    .andExpect(jsonPath("$[1].remindAt").value("2027-01-11T16:00:00Z"))
                    // 07:00 sáng hôm sau (giờ Việt Nam)
                    .andExpect(jsonPath("$[1].scheduledAt").value("2027-01-12T00:00:00Z"));
        }
    }
}
