package com.aiworkassistant.user;

import static com.aiworkassistant.support.AuthFlow.PASSWORD;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aiworkassistant.support.AuthFlow;
import com.aiworkassistant.support.AuthFlow.Session;
import com.aiworkassistant.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** FR-AUTH-04, FR-AUTH-05 và cài đặt người dùng (docs/API.md §3.2). */
@IntegrationTest
class UserIntegrationTest {

    @Autowired
    MockMvc mvc;

    Session session;

    @BeforeEach
    void setUp() throws Exception {
        session = AuthFlow.register(mvc);
    }

    private MockHttpServletRequestBuilder authed(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, session.bearer());
    }

    @Test
    void shouldRequireAuthentication() throws Exception {
        mvc.perform(get("/api/v1/users/me")).andExpect(status().isUnauthorized());
    }

    @Nested
    class Profile {

        @Test
        void shouldReturnAndUpdateProfile() throws Exception {
            mvc.perform(authed(get("/api/v1/users/me")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(session.userId()))
                    .andExpect(jsonPath("$.timezone").value("Asia/Ho_Chi_Minh"))
                    .andExpect(jsonPath("$.locale").value("vi"));

            mvc.perform(authed(put("/api/v1/users/me"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fullName\":\" Trần B \",\"timezone\":\"Europe/London\",\"locale\":\"en\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.fullName").value("Trần B"))
                    .andExpect(jsonPath("$.timezone").value("Europe/London"))
                    .andExpect(jsonPath("$.locale").value("en"));
        }

        @Test
        void shouldRejectInvalidProfile() throws Exception {
            mvc.perform(authed(put("/api/v1/users/me"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fullName\":\"A\",\"timezone\":\"Nowhere/City\",\"locale\":\"vi\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("timezone"))
                    .andExpect(jsonPath("$.errors[0].message").value("Múi giờ không hợp lệ"));
        }
    }

    @Nested
    class Settings {

        @Test
        void shouldReturnDefaults() throws Exception {
            mvc.perform(authed(get("/api/v1/users/me/settings")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.workStartTime").value("08:30"))
                    .andExpect(jsonPath("$.workEndTime").value("17:30"))
                    .andExpect(jsonPath("$.workDays").value(contains(1, 2, 3, 4, 5)))
                    .andExpect(jsonPath("$.defaultReminderMinutes").value(30))
                    .andExpect(jsonPath("$.quietHoursStart").doesNotExist());
        }

        @Test
        void shouldUpdateAndNormalizeWorkDays() throws Exception {
            mvc.perform(authed(put("/api/v1/users/me/settings"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"workStartTime":"09:00","workEndTime":"18:00","workDays":[6,1,1,3],
                                     "defaultReminderMinutes":15,"quietHoursStart":"22:00","quietHoursEnd":"07:00"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.workDays").value(contains(1, 3, 6)))
                    .andExpect(jsonPath("$.quietHoursStart").value("22:00"))
                    .andExpect(jsonPath("$.defaultReminderMinutes").value(15));

            mvc.perform(authed(get("/api/v1/users/me/settings")))
                    .andExpect(jsonPath("$.workStartTime").value("09:00"))
                    .andExpect(jsonPath("$.quietHoursEnd").value("07:00"));
        }

        @Test
        void shouldRejectInconsistentSettings() throws Exception {
            mvc.perform(authed(put("/api/v1/users/me/settings"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"workStartTime":"18:00","workEndTime":"09:00","workDays":[8],
                                     "quietHoursStart":"22:00"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[*].field").value(hasItem("workHoursValid")))
                    .andExpect(jsonPath("$.errors[*].field").value(hasItem("quietHoursValid")))
                    .andExpect(jsonPath("$.errors[*].field").value(hasItem("workDays[0]")));
        }
    }

    @Nested
    class Password {

        @Test
        void shouldRejectWrongCurrentPassword() throws Exception {
            mvc.perform(authed(put("/api/v1/users/me/password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"currentPassword\":\"Wrong1234\",\"newPassword\":\"NewSecret456\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INCORRECT_PASSWORD"));
        }

        @Test
        void shouldChangePasswordAndRevokeOtherSessionsOnly() throws Exception {
            Session otherDevice = AuthFlow.login(mvc, session.email(), PASSWORD);

            mvc.perform(authed(put("/api/v1/users/me/password"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"currentPassword\":\"%s\",\"newPassword\":\"NewSecret456\"}"
                                    .formatted(PASSWORD)))
                    .andExpect(status().isNoContent());

            // Phiên hiện tại vẫn dùng được, phiên trên thiết bị khác bị thu hồi
            mvc.perform(post("/api/v1/auth/refresh").cookie(session.refreshCookie()))
                    .andExpect(status().isOk());
            mvc.perform(post("/api/v1/auth/refresh").cookie(otherDevice.refreshCookie()))
                    .andExpect(status().isUnauthorized());

            mvc.perform(AuthFlow.fromRandomIp(post("/api/v1/auth/login"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(AuthFlow.loginJson(session.email(), PASSWORD)))
                    .andExpect(status().isUnauthorized());
            AuthFlow.login(mvc, session.email(), "NewSecret456");
        }
    }

    @Nested
    class DeleteAccount {

        @Test
        void shouldRequireCorrectPassword() throws Exception {
            mvc.perform(authed(delete("/api/v1/users/me"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"password\":\"Wrong1234\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INCORRECT_PASSWORD"));
        }

        @Test
        void shouldDeleteAccountAndAllSessions() throws Exception {
            mvc.perform(authed(delete("/api/v1/users/me"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"password\":\"%s\"}".formatted(PASSWORD)))
                    .andExpect(status().isNoContent());

            mvc.perform(authed(get("/api/v1/users/me"))).andExpect(status().isNotFound());
            mvc.perform(post("/api/v1/auth/refresh").cookie(session.refreshCookie()))
                    .andExpect(status().isUnauthorized());
            mvc.perform(AuthFlow.fromRandomIp(post("/api/v1/auth/login"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(AuthFlow.loginJson(session.email(), PASSWORD)))
                    .andExpect(status().isUnauthorized());
        }
    }
}
