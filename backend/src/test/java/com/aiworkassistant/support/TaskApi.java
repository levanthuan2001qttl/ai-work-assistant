package com.aiworkassistant.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aiworkassistant.support.AuthFlow.Session;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Gọi API task/lời nhắc trong integration test thay cho một người dùng. */
public record TaskApi(MockMvc mvc, Session session) {

    public MockHttpServletRequestBuilder authed(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, session.bearer());
    }

    public ResultActions createTask(String json) throws Exception {
        return mvc.perform(authed(post("/api/v1/tasks"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    /** Tạo task, trả về id. */
    public String task(String json) throws Exception {
        return JsonPath.read(body(createTask(json).andExpect(status().isCreated())), "$.id");
    }

    /** Đổi hạn (null = bỏ hạn), giữ nguyên các trường khác. */
    public ResultActions changeDue(String taskId, String dueAt) throws Exception {
        String current =
                body(mvc.perform(authed(get("/api/v1/tasks/" + taskId))).andExpect(status().isOk()));
        String title = JsonPath.read(current, "$.title");
        String priority = JsonPath.read(current, "$.priority");
        Number version = JsonPath.read(current, "$.version");
        String due = dueAt == null ? "null" : "\"" + dueAt + "\"";
        return mvc.perform(authed(put("/api/v1/tasks/" + taskId))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title":"%s","priority":"%s","dueAt":%s,"version":%d}
                        """.formatted(title, priority, due, version.longValue())));
    }

    public ResultActions changeStatus(String taskId, String status) throws Exception {
        return mvc.perform(authed(patch("/api/v1/tasks/" + taskId + "/status"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"%s\"}".formatted(status)));
    }

    public ResultActions reminders(String taskId) throws Exception {
        return mvc.perform(authed(get("/api/v1/tasks/" + taskId + "/reminders")));
    }

    public ResultActions addReminder(String taskId, String json) throws Exception {
        return mvc.perform(authed(post("/api/v1/tasks/" + taskId + "/reminders"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    /** Thêm lời nhắc, trả về id. */
    public String reminder(String taskId, String json) throws Exception {
        return JsonPath.read(body(addReminder(taskId, json).andExpect(status().isCreated())), "$.id");
    }

    public ResultActions updateSettings(String json) throws Exception {
        return mvc.perform(authed(put("/api/v1/users/me/settings"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    /** Cài giờ yên lặng, giữ các cài đặt khác ở mặc định. */
    public void quietHours(String start, String end) throws Exception {
        updateSettings("""
                        {"workStartTime":"08:30","workEndTime":"17:30","workDays":[1,2,3,4,5],
                         "defaultReminderMinutes":30,"quietHoursStart":"%s","quietHoursEnd":"%s"}
                        """.formatted(start, end)).andExpect(status().isOk());
    }

    public static String body(ResultActions actions) throws Exception {
        return actions.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}
