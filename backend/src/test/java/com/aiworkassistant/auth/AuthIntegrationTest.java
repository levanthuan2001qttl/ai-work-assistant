package com.aiworkassistant.auth;

import static com.aiworkassistant.support.AuthFlow.COOKIE;
import static com.aiworkassistant.support.AuthFlow.PASSWORD;
import static com.aiworkassistant.support.AuthFlow.fromRandomIp;
import static com.aiworkassistant.support.AuthFlow.loginJson;
import static com.aiworkassistant.support.AuthFlow.registerJson;
import static com.aiworkassistant.support.AuthFlow.uniqueEmail;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aiworkassistant.auth.repository.RefreshTokenRepository;
import com.aiworkassistant.support.AuthFlow;
import com.aiworkassistant.support.AuthFlow.Session;
import com.aiworkassistant.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockCookie;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** FR-AUTH-01 → 03, 06 và US-01 (docs/PRD.md). */
@IntegrationTest
class AuthIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    RefreshTokenRepository refreshTokens;

    @Nested
    class Register {

        @Test
        void shouldCreateAccountWithDefaultSettingsAndStartSession() throws Exception {
            String email = uniqueEmail();

            MvcResult result = mvc.perform(fromRandomIp(post("/api/v1/auth/register"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"%s","password":"Secret123","fullName":"  Nguyễn Văn A ","timezone":"Asia/Bangkok","locale":"en"}
                                    """.formatted(email.toUpperCase())))
                    .andExpect(status().isCreated())
                    .andExpect(header().string(HttpHeaders.LOCATION, "/api/v1/users/me"))
                    .andExpect(jsonPath("$.tokenType").value("Bearer"))
                    .andExpect(jsonPath("$.expiresIn").value(900))
                    .andExpect(jsonPath("$.user.email").value(email))
                    .andExpect(jsonPath("$.user.fullName").value("Nguyễn Văn A"))
                    .andExpect(jsonPath("$.user.timezone").value("Asia/Bangkok"))
                    .andExpect(jsonPath("$.user.locale").value("en"))
                    .andExpect(jsonPath("$.user.role").value("USER"))
                    .andExpect(jsonPath("$.refreshToken").doesNotExist())
                    .andReturn();

            MockCookie cookie = (MockCookie) result.getResponse().getCookie(COOKIE);
            assertThat(cookie).isNotNull();
            assertThat(cookie.isHttpOnly()).isTrue();
            assertThat(cookie.getSecure()).isTrue();
            assertThat(cookie.getSameSite()).isEqualTo("Strict");
            assertThat(cookie.getPath()).isEqualTo("/api/v1/auth");
            assertThat(cookie.getMaxAge()).isGreaterThan(29 * 24 * 3600);

            String userId = JsonPath.read(result.getResponse().getContentAsString(), "$.user.id");
            Integer reminder = jdbc.queryForObject(
                    "select default_reminder_minutes from user_settings where user_id = ?::uuid",
                    Integer.class,
                    userId);
            assertThat(reminder).isEqualTo(30);
        }

        @Test
        void shouldRejectDuplicateEmailIgnoringCase() throws Exception {
            Session existing = AuthFlow.register(mvc);

            mvc.perform(fromRandomIp(post("/api/v1/auth/register"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(registerJson(existing.email().toUpperCase(), PASSWORD)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"));
        }

        @Test
        void shouldValidateEveryField() throws Exception {
            mvc.perform(fromRandomIp(post("/api/v1/auth/register"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"not-an-email","password":"onlyletters","fullName":"","timezone":"Mars/Base","locale":"fr"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.errors[*].field")
                            .value(containsInAnyOrder("email", "password", "fullName", "timezone", "locale")));
        }

        @Test
        void shouldReturnRefreshTokenInBodyForMobile() throws Exception {
            mvc.perform(fromRandomIp(post("/api/v1/auth/register"))
                            .header("X-Client-Type", "mobile")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(registerJson(uniqueEmail(), PASSWORD)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.refreshToken").isString())
                    .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
        }

        @Test
        void shouldLimitRegistrationsPerIp() throws Exception {
            for (int i = 0; i < 10; i++) {
                mvc.perform(post("/api/v1/auth/register")
                                .with(r -> {
                                    r.setRemoteAddr("192.0.2.10");
                                    return r;
                                })
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(registerJson(uniqueEmail(), PASSWORD)))
                        .andExpect(status().isCreated());
            }

            mvc.perform(post("/api/v1/auth/register")
                            .with(r -> {
                                r.setRemoteAddr("192.0.2.10");
                                return r;
                            })
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(registerJson(uniqueEmail(), PASSWORD)))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                    .andExpect(header().exists(HttpHeaders.RETRY_AFTER));
        }
    }

    @Nested
    class Login {

        @Test
        void shouldLoginCaseInsensitiveAndAccessProtectedApi() throws Exception {
            Session registered = AuthFlow.register(mvc);

            Session session = AuthFlow.login(mvc, registered.email().toUpperCase(), PASSWORD);

            mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, session.bearer()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value(registered.email()));
            assertThat(jdbc.queryForObject(
                            "select last_login_at is not null from users where id = ?::uuid",
                            Boolean.class,
                            session.userId()))
                    .isTrue();
        }

        @Test
        void shouldRejectWrongPasswordAndUnknownEmailTheSameWay() throws Exception {
            Session registered = AuthFlow.register(mvc);

            mvc.perform(fromRandomIp(post("/api/v1/auth/login"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginJson(registered.email(), "Wrong1234")))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

            mvc.perform(fromRandomIp(post("/api/v1/auth/login"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginJson(uniqueEmail(), PASSWORD)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }

        @Test
        void shouldRejectLockedAccount() throws Exception {
            Session registered = AuthFlow.register(mvc);
            jdbc.update("update users set status = 'LOCKED' where id = ?::uuid", registered.userId());

            mvc.perform(fromRandomIp(post("/api/v1/auth/login"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginJson(registered.email(), PASSWORD)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
        }

        @Test
        void shouldBlockAfterFiveFailedAttemptsFromSameIpAndEmail() throws Exception {
            Session registered = AuthFlow.register(mvc);
            String ip = "198.51.100.7";

            for (int i = 0; i < 5; i++) {
                mvc.perform(post("/api/v1/auth/login")
                                .with(r -> {
                                    r.setRemoteAddr(ip);
                                    return r;
                                })
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(loginJson(registered.email(), "Wrong1234")))
                        .andExpect(status().isUnauthorized());
            }

            // Kể cả mật khẩu đúng cũng bị chặn trong cửa sổ hiện tại
            mvc.perform(post("/api/v1/auth/login")
                            .with(r -> {
                                r.setRemoteAddr(ip);
                                return r;
                            })
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginJson(registered.email(), PASSWORD)))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(header().exists(HttpHeaders.RETRY_AFTER));

            // IP khác vẫn đăng nhập được
            AuthFlow.login(mvc, registered.email(), PASSWORD);
        }
    }

    @Nested
    class Refresh {

        @Test
        void shouldRotateRefreshToken() throws Exception {
            Session session = AuthFlow.register(mvc);

            MvcResult first = refresh(session.refreshCookie())
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").isString())
                    .andExpect(jsonPath("$.user.id").value(session.userId()))
                    .andReturn();
            Cookie rotated = first.getResponse().getCookie(COOKIE);

            assertThat(rotated.getValue()).isNotEqualTo(session.refreshCookie().getValue());
            refresh(rotated).andExpect(status().isOk());
        }

        @Test
        void shouldAcceptRecentlyRotatedTokenWithinOverlapPeriod() throws Exception {
            Session session = AuthFlow.register(mvc);
            Cookie rotated =
                    refresh(session.refreshCookie()).andReturn().getResponse().getCookie(COOKIE);

            // Tải lại trang khi response refresh chưa về / hai tab: token cũ vẫn đổi được trong 30 giây
            Cookie fromOldToken = refresh(session.refreshCookie())
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getCookie(COOKIE);

            refresh(rotated).andExpect(status().isOk());
            refresh(fromOldToken).andExpect(status().isOk());
        }

        @Test
        void shouldNotReviveSessionEndedWithinOverlapPeriod() throws Exception {
            Session session = AuthFlow.register(mvc);
            Cookie rotated =
                    refresh(session.refreshCookie()).andReturn().getResponse().getCookie(COOKIE);
            mvc.perform(post("/api/v1/auth/logout").cookie(rotated)).andExpect(status().isNoContent());

            refresh(session.refreshCookie()).andExpect(status().isUnauthorized());
        }

        @Test
        void shouldRevokeWholeSessionWhenOldTokenIsReused() throws Exception {
            Session session = AuthFlow.register(mvc);
            Cookie rotated =
                    refresh(session.refreshCookie()).andReturn().getResponse().getCookie(COOKIE);
            jdbc.update(
                    "update refresh_tokens set revoked_at = now() - interval '5 minutes' where token_hash = ?",
                    AuthFlow.sha256(session.refreshCookie().getValue()));

            refresh(session.refreshCookie())
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

            // Token mới nhất của phiên cũng bị thu hồi (nghi bị đánh cắp)
            refresh(rotated).andExpect(status().isUnauthorized());
        }

        @Test
        void shouldRejectMissingUnknownAndExpiredTokens() throws Exception {
            mvc.perform(post("/api/v1/auth/refresh")).andExpect(status().isUnauthorized());
            refresh(new Cookie(COOKIE, "unknown-token")).andExpect(status().isUnauthorized());

            Session session = AuthFlow.register(mvc);
            jdbc.update(
                    "update refresh_tokens set expires_at = now() - interval '1 second' where token_hash = ?",
                    AuthFlow.sha256(session.refreshCookie().getValue()));
            refresh(session.refreshCookie()).andExpect(status().isUnauthorized());
        }

        @Test
        void shouldEndSessionWhenAccountGetsLocked() throws Exception {
            Session session = AuthFlow.register(mvc);
            jdbc.update("update users set status = 'LOCKED' where id = ?::uuid", session.userId());

            refresh(session.refreshCookie()).andExpect(status().isUnauthorized());

            UUID familyId = refreshTokens
                    .findByTokenHash(AuthFlow.sha256(session.refreshCookie().getValue()))
                    .orElseThrow()
                    .getFamilyId();
            assertThat(refreshTokens.countByFamilyIdAndRevokedAtIsNull(familyId))
                    .isZero();
        }

        @Test
        void shouldSupportMobileClientsWithTokenInBody() throws Exception {
            MvcResult registered = mvc.perform(fromRandomIp(post("/api/v1/auth/register"))
                            .header("X-Client-Type", "mobile")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(registerJson(uniqueEmail(), PASSWORD)))
                    .andReturn();
            String token = JsonPath.read(registered.getResponse().getContentAsString(), "$.refreshToken");

            mvc.perform(post("/api/v1/auth/refresh")
                            .header("X-Client-Type", "mobile")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"refreshToken\":\"%s\"}".formatted(token)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.refreshToken").value(not(token)));
        }

        private org.springframework.test.web.servlet.ResultActions refresh(Cookie cookie) throws Exception {
            return mvc.perform(post("/api/v1/auth/refresh").cookie(cookie));
        }
    }

    @Nested
    class Logout {

        @Test
        void shouldEndSessionAndClearCookie() throws Exception {
            Session session = AuthFlow.register(mvc);

            MvcResult result = mvc.perform(post("/api/v1/auth/logout").cookie(session.refreshCookie()))
                    .andExpect(status().isNoContent())
                    .andReturn();

            assertThat(result.getResponse().getCookie(COOKIE).getMaxAge()).isZero();
            mvc.perform(post("/api/v1/auth/refresh").cookie(session.refreshCookie()))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void shouldSucceedEvenWithoutSession() throws Exception {
            mvc.perform(post("/api/v1/auth/logout")).andExpect(status().isNoContent());
            mvc.perform(post("/api/v1/auth/logout")
                            .header("X-Client-Type", "mobile")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"refreshToken\":\"nope\"}"))
                    .andExpect(status().isNoContent());
        }
    }

    @Test
    void openApiShouldNotExposeAuthUserAsRequestParameter() throws Exception {
        String spec = mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        assertThat(spec).contains("/api/v1/auth/login", "/api/v1/users/me").doesNotContain("\"name\":\"user\"");
    }
}
