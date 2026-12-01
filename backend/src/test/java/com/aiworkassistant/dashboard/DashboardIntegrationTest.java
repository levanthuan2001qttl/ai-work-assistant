package com.aiworkassistant.dashboard;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aiworkassistant.support.AuthFlow;
import com.aiworkassistant.support.AuthFlow.Session;
import com.aiworkassistant.support.IntegrationTest;
import com.aiworkassistant.support.MutableClock;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-DASH-01 → 04. Thời điểm cố định: 2026-12-03 10:00 giờ Việt Nam (03:00 UTC). "Hôm nay" theo múi giờ Asia/Ho_Chi_Minh
 * là [2026-12-02T17:00Z, 2026-12-03T17:00Z).
 */
@IntegrationTest
class DashboardIntegrationTest {

    static final Instant NOW = Instant.parse("2026-12-03T03:00:00Z");

    @Autowired
    MockMvc mvc;

    @Autowired
    MutableClock clock;

    Session session;

    @BeforeEach
    void setUp() throws Exception {
        session = AuthFlow.register(mvc);
        clock.fixAt(NOW);
    }

    @AfterEach
    void resetClock() {
        clock.reset();
    }

    private MockHttpServletRequestBuilder authed(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, session.bearer());
    }

    private String task(String title, String dueAt) throws Exception {
        String due = dueAt == null ? "" : ",\"dueAt\":\"" + dueAt + "\"";
        String body = mvc.perform(authed(post("/api/v1/tasks"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"%s\"%s}".formatted(title, due)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private void setStatus(String id, String status) throws Exception {
        mvc.perform(authed(patch("/api/v1/tasks/" + id + "/status"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"%s\"}".formatted(status)))
                .andExpect(status().isOk());
    }

    @Test
    void shouldComputeCountsInUserTimeZone() throws Exception {
        task("Quá hạn hôm qua", "2026-12-02T10:00:00Z"); // 17:00 ngày 2 (VN)
        task("Quá hạn sáng nay", "2026-12-03T01:00:00Z"); // 08:00 ngày 3 → quá hạn và đến hạn hôm nay
        String inProgress = task("Chiều nay", "2026-12-03T09:00:00Z"); // 16:00 ngày 3
        setStatus(inProgress, "IN_PROGRESS");
        task("Tối muộn hôm nay", "2026-12-03T16:59:00Z"); // 23:59 ngày 3
        task("Rạng sáng mai", "2026-12-03T17:30:00Z"); // 00:30 ngày 4 → không phải hôm nay
        task("Không hạn", null);
        String cancelled = task("Đã hủy", "2026-12-01T00:00:00Z");
        setStatus(cancelled, "CANCELLED");

        mvc.perform(authed(get("/api/v1/dashboard/summary")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.counts.todo").value(5))
                .andExpect(jsonPath("$.counts.inProgress").value(1))
                .andExpect(jsonPath("$.counts.overdue").value(2))
                .andExpect(jsonPath("$.counts.dueToday").value(3));
    }

    @Test
    void shouldCountCompletionsPerLocalDayForLast7Days() throws Exception {
        String a = task("A", null);
        String b = task("B", null);
        String c = task("C", null);
        String old = task("Cũ", null);

        // 23:30 ngày 2 giờ VN (16:30Z) → tính cho ngày 2, không phải ngày 3 dù cùng ngày UTC 2
        clock.fixAt(Instant.parse("2026-12-02T16:30:00Z"));
        setStatus(a, "DONE");
        // 00:30 ngày 3 giờ VN (17:30Z ngày 2 UTC) → tính cho ngày 3
        clock.fixAt(Instant.parse("2026-12-02T17:30:00Z"));
        setStatus(b, "DONE");
        clock.fixAt(NOW);
        setStatus(c, "DONE");
        // 8 ngày trước → ngoài biểu đồ 7 ngày
        clock.fixAt(Instant.parse("2026-11-25T03:00:00Z"));
        setStatus(old, "DONE");
        clock.fixAt(NOW);

        mvc.perform(authed(get("/api/v1/dashboard/summary")))
                .andExpect(jsonPath("$.completedLast7Days").value(3))
                .andExpect(jsonPath("$.completedByDay", hasSize(7)))
                .andExpect(jsonPath("$.completedByDay[0].date").value("2026-11-27"))
                .andExpect(jsonPath("$.completedByDay[5].date").value("2026-12-02"))
                .andExpect(jsonPath("$.completedByDay[5].count").value(1))
                .andExpect(jsonPath("$.completedByDay[6].date").value("2026-12-03"))
                .andExpect(jsonPath("$.completedByDay[6].count").value(2));
    }

    @Test
    void shouldListTodayWithOverdueFirstAndUpcomingSeparately() throws Exception {
        String yesterday = task("Hôm qua", "2026-12-02T10:00:00Z");
        String thisMorning = task("Sáng nay", "2026-12-03T01:00:00Z");
        String tonight = task("Tối nay", "2026-12-03T14:00:00Z");
        String done = task("Đã xong hôm nay", "2026-12-03T05:00:00Z");
        setStatus(done, "DONE");
        String tomorrow = task("Ngày mai", "2026-12-04T02:00:00Z");
        String nextWeek = task("Tuần sau", "2026-12-09T02:00:00Z");
        task("Xa", "2026-12-20T02:00:00Z");

        mvc.perform(authed(get("/api/v1/dashboard/today")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(contains(yesterday, thisMorning, tonight)))
                .andExpect(jsonPath("$[0].overdue").value(true))
                .andExpect(jsonPath("$[2].overdue").value(false));

        mvc.perform(authed(get("/api/v1/dashboard/upcoming")))
                .andExpect(jsonPath("$[*].id").value(contains(tomorrow, nextWeek)));
        mvc.perform(authed(get("/api/v1/dashboard/upcoming?days=1")))
                .andExpect(jsonPath("$[*].id").value(contains(tomorrow)));
    }

    @Test
    void shouldUseUpdatedTimeZoneForToday() throws Exception {
        // 01:00Z ngày 3 = 08:00 ngày 3 ở Việt Nam, nhưng là 20:00 ngày 2 ở New York (đã qua "hôm nay" của họ)
        task("Mốc", "2026-12-03T01:00:00Z");
        mvc.perform(authed(put("/api/v1/users/me"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"A\",\"timezone\":\"America/New_York\",\"locale\":\"vi\"}"))
                .andExpect(status().isOk());

        // Ở New York lúc này là 22:00 ngày 2 → hôm nay là ngày 2, task (20:00 ngày 2) quá hạn và đến hạn hôm nay
        mvc.perform(authed(get("/api/v1/dashboard/summary")))
                .andExpect(jsonPath("$.counts.overdue").value(1))
                .andExpect(jsonPath("$.counts.dueToday").value(1))
                .andExpect(jsonPath("$.completedByDay[6].date").value("2026-12-02"));
    }

    @Test
    void shouldValidateUpcomingDaysAndRequireLogin() throws Exception {
        mvc.perform(authed(get("/api/v1/dashboard/upcoming?days=0"))).andExpect(status().isBadRequest());
        mvc.perform(authed(get("/api/v1/dashboard/upcoming?days=31"))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/dashboard/summary")).andExpect(status().isUnauthorized());
    }

    @Test
    void shouldReturnZerosForNewUser() throws Exception {
        mvc.perform(authed(get("/api/v1/dashboard/summary")))
                .andExpect(jsonPath("$.counts.todo").value(0))
                .andExpect(jsonPath("$.completedLast7Days").value(0));
        mvc.perform(authed(get("/api/v1/dashboard/today"))).andExpect(jsonPath("$", hasSize(0)));
    }
}
