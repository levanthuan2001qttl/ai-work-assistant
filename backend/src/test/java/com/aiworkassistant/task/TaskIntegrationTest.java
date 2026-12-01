package com.aiworkassistant.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aiworkassistant.support.AuthFlow;
import com.aiworkassistant.support.AuthFlow.Session;
import com.aiworkassistant.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** FR-TASK-01 → 06 (docs/PRD.md), docs/API.md §3.3. */
@IntegrationTest
class TaskIntegrationTest {

    @Autowired
    MockMvc mvc;

    Session session;

    @BeforeEach
    void setUp() throws Exception {
        session = AuthFlow.register(mvc);
    }

    private MockHttpServletRequestBuilder as(Session who, MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, who.bearer());
    }

    private ResultActions createTask(String json) throws Exception {
        return mvc.perform(as(session, post("/api/v1/tasks"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private String createTaskId(String json) throws Exception {
        String body = createTask(json)
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private String titleJson(String title, String extra) {
        return "{\"title\":\"%s\"%s}".formatted(title, extra.isEmpty() ? "" : "," + extra);
    }

    @Nested
    class Create {

        @Test
        void shouldCreateWithDefaultsAndNormalizeDueDateToUtc() throws Exception {
            createTask("""
                            {"title":"  Gửi báo cáo tuần ","description":"Dự án X","dueAt":"2026-12-04T15:00:00+07:00","estimatedMinutes":45}
                            """)
                    .andExpect(status().isCreated())
                    .andExpect(
                            header().string(HttpHeaders.LOCATION, org.hamcrest.Matchers.startsWith("/api/v1/tasks/")))
                    .andExpect(jsonPath("$.title").value("Gửi báo cáo tuần"))
                    .andExpect(jsonPath("$.status").value("TODO"))
                    .andExpect(jsonPath("$.priority").value("MEDIUM"))
                    .andExpect(jsonPath("$.source").value("WEB"))
                    .andExpect(jsonPath("$.version").value(0))
                    .andExpect(jsonPath("$.dueAt").value("2026-12-04T08:00:00Z"))
                    .andExpect(jsonPath("$.estimatedMinutes").value(45))
                    .andExpect(jsonPath("$.completedAt").value(nullValue()))
                    .andExpect(jsonPath("$.createdAt").value(notNullValue()));
        }

        @Test
        void shouldValidateInput() throws Exception {
            createTask("""
                            {"title":"  ","priority":"VERY_HIGH","estimatedMinutes":0}
                            """)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

            createTask(titleJson("x".repeat(201), "\"estimatedMinutes\":0"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[*].field")
                            .value(org.hamcrest.Matchers.containsInAnyOrder("title", "estimatedMinutes")));
        }

        @Test
        void shouldRequireAuthentication() throws Exception {
            mvc.perform(post("/api/v1/tasks")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(titleJson("A", "")))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    class ReadUpdateDelete {

        @Test
        void shouldHideTasksOfOtherUsers() throws Exception {
            String id = createTaskId(titleJson("Bí mật", ""));
            Session other = AuthFlow.register(mvc);

            mvc.perform(as(other, get("/api/v1/tasks/" + id))).andExpect(status().isNotFound());
            mvc.perform(as(other, put("/api/v1/tasks/" + id))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Hack\",\"priority\":\"LOW\",\"version\":0}"))
                    .andExpect(status().isNotFound());
            mvc.perform(as(other, patch("/api/v1/tasks/" + id + "/status"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"DONE\"}"))
                    .andExpect(status().isNotFound());
            mvc.perform(as(other, delete("/api/v1/tasks/" + id))).andExpect(status().isNotFound());
            mvc.perform(as(other, get("/api/v1/tasks")))
                    .andExpect(jsonPath("$.totalItems").value(0));

            mvc.perform(as(session, get("/api/v1/tasks/" + id)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.title").value("Bí mật"));
        }

        @Test
        void shouldReturn400ForMalformedIdAnd404ForUnknownId() throws Exception {
            mvc.perform(as(session, get("/api/v1/tasks/not-a-uuid"))).andExpect(status().isBadRequest());
            mvc.perform(as(session, get("/api/v1/tasks/0193a1b2-0000-7000-8000-000000000099")))
                    .andExpect(status().isNotFound());
        }

        @Test
        void shouldUpdateWithVersionCheckAndAllowClearingFields() throws Exception {
            String id =
                    createTaskId(titleJson("Bản nháp", "\"dueAt\":\"2026-12-04T08:00:00Z\",\"estimatedMinutes\":30"));

            mvc.perform(as(session, put("/api/v1/tasks/" + id))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title":"Bản chính","description":"Chi tiết","priority":"URGENT","dueAt":null,"estimatedMinutes":null,"version":0}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.title").value("Bản chính"))
                    .andExpect(jsonPath("$.priority").value("URGENT"))
                    .andExpect(jsonPath("$.dueAt").value(nullValue()))
                    .andExpect(jsonPath("$.estimatedMinutes").value(nullValue()))
                    .andExpect(jsonPath("$.version").value(1));

            // Sửa lại với version cũ → xung đột
            mvc.perform(as(session, put("/api/v1/tasks/" + id))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Ghi đè\",\"priority\":\"LOW\",\"version\":0}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));
        }

        @Test
        void shouldSoftDelete() throws Exception {
            String id = createTaskId(titleJson("Xóa tôi", ""));

            mvc.perform(as(session, delete("/api/v1/tasks/" + id))).andExpect(status().isNoContent());

            mvc.perform(as(session, get("/api/v1/tasks/" + id))).andExpect(status().isNotFound());
            mvc.perform(as(session, delete("/api/v1/tasks/" + id))).andExpect(status().isNotFound());
            mvc.perform(as(session, get("/api/v1/tasks")))
                    .andExpect(jsonPath("$.totalItems").value(0));
        }
    }

    @Nested
    class Status {

        private ResultActions changeStatus(String id, String status) throws Exception {
            return mvc.perform(as(session, patch("/api/v1/tasks/" + id + "/status"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"status\":\"%s\"}".formatted(status)));
        }

        @Test
        void shouldFollowLifecycle() throws Exception {
            String id = createTaskId(titleJson("Vòng đời", ""));

            changeStatus(id, "IN_PROGRESS")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.startedAt").value(notNullValue()));
            changeStatus(id, "DONE")
                    .andExpect(jsonPath("$.status").value("DONE"))
                    .andExpect(jsonPath("$.completedAt").value(notNullValue()))
                    .andExpect(jsonPath("$.version").value(2));
            changeStatus(id, "DONE")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.version").value(2));
            changeStatus(id, "CANCELLED")
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));
            changeStatus(id, "TODO")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.completedAt").value(nullValue()));
        }

        @Test
        void shouldRejectUnknownStatus() throws Exception {
            String id = createTaskId(titleJson("A", ""));

            changeStatus(id, "ARCHIVED").andExpect(status().isBadRequest());
        }
    }

    @Nested
    class ListAndFilter {

        String overdueHigh;
        String dueSoonUrgent;
        String noDueLow;
        String doneMedium;

        @BeforeEach
        void seed() throws Exception {
            Instant past = Instant.now().minus(2, ChronoUnit.DAYS);
            Instant soon = Instant.now().plus(1, ChronoUnit.DAYS);
            overdueHigh =
                    createTaskId(titleJson("Báo cáo quý", "\"priority\":\"HIGH\",\"dueAt\":\"%s\"".formatted(past)));
            dueSoonUrgent = createTaskId(
                    titleJson("Sửa lỗi 100% khẩn", "\"priority\":\"URGENT\",\"dueAt\":\"%s\"".formatted(soon)));
            noDueLow = createTaskId(titleJson("Đọc sách", "\"priority\":\"LOW\""));
            doneMedium = createTaskId(titleJson("BÁO CÁO tháng", "\"dueAt\":\"%s\"".formatted(past)));
            mvc.perform(as(session, patch("/api/v1/tasks/" + doneMedium + "/status"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"DONE\"}"))
                    .andExpect(status().isOk());
        }

        private ResultActions list(String query) throws Exception {
            return mvc.perform(as(session, get("/api/v1/tasks?" + query)));
        }

        @Test
        void shouldSortByDueDateWithTasksWithoutDueDateLast() throws Exception {
            list("").andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalItems").value(4))
                    .andExpect(jsonPath("$.items[3].id").value(noDueLow))
                    .andExpect(jsonPath("$.items[0].overdue").isBoolean())
                    .andExpect(jsonPath("$.items[0].description").doesNotExist());
        }

        @Test
        void shouldSortByRealPriorityOrder() throws Exception {
            list("sort=priority,desc")
                    .andExpect(jsonPath("$.items[*].priority").value(contains("URGENT", "HIGH", "MEDIUM", "LOW")));
            list("sort=priority,asc")
                    .andExpect(jsonPath("$.items[*].priority").value(contains("LOW", "MEDIUM", "HIGH", "URGENT")));
        }

        @Test
        void shouldFilterByStatusPriorityAndOverdue() throws Exception {
            list("status=TODO,IN_PROGRESS").andExpect(jsonPath("$.totalItems").value(3));
            list("priority=HIGH,URGENT").andExpect(jsonPath("$.totalItems").value(2));
            list("overdue=true")
                    .andExpect(jsonPath("$.items", hasSize(1)))
                    .andExpect(jsonPath("$.items[0].id").value(overdueHigh))
                    .andExpect(jsonPath("$.items[0].overdue").value(true));
        }

        @Test
        void shouldFilterByDueRange() throws Exception {
            String from = Instant.now().toString();
            String to = Instant.now().plus(3, ChronoUnit.DAYS).toString();

            list("dueFrom=" + from + "&dueTo=" + to)
                    .andExpect(jsonPath("$.items", hasSize(1)))
                    .andExpect(jsonPath("$.items[0].id").value(dueSoonUrgent));
        }

        @Test
        void shouldSearchTitleCaseInsensitiveWithVietnameseAndEscapeWildcards() throws Exception {
            list("q=báo cáo").andExpect(jsonPath("$.totalItems").value(2));
            list("q=100%").andExpect(jsonPath("$.items[0].id").value(dueSoonUrgent));
            list("q=%").andExpect(jsonPath("$.totalItems").value(1));
        }

        @Test
        void shouldPaginate() throws Exception {
            list("size=3&page=0")
                    .andExpect(jsonPath("$.items", hasSize(3)))
                    .andExpect(jsonPath("$.totalItems").value(4))
                    .andExpect(jsonPath("$.totalPages").value(2));
            list("size=3&page=1").andExpect(jsonPath("$.items", hasSize(1)));
        }

        @Test
        void shouldRejectInvalidQuery() throws Exception {
            list("sort=title,asc")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("sort"))
                    .andExpect(jsonPath("$.errors[0].message").value("Cách sắp xếp không hợp lệ (ví dụ: dueAt,asc)"));
            list("size=500").andExpect(status().isBadRequest());
            list("status=ARCHIVED")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].message").value("Giá trị không hợp lệ"));
        }
    }

    @Test
    void openApiShouldDescribeTaskEndpointsWithQueryParameters() throws Exception {
        String spec = mvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString();

        assertThat(spec).contains("/api/v1/tasks/{id}/status", "\"name\":\"overdue\"", "\"name\":\"sort\"");
    }
}
