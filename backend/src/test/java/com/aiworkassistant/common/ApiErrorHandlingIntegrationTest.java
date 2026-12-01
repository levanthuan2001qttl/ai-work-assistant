package com.aiworkassistant.common;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aiworkassistant.support.IntegrationTest;
import com.aiworkassistant.support.TestTokens;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.web.servlet.MockMvc;

/** Kiểm tra định dạng lỗi RFC 9457 và bảo mật dùng chung (docs/API.md §1). */
@IntegrationTest
class ApiErrorHandlingIntegrationTest {

    private static final String BASE = "/api/v1/test-support";

    @Autowired
    MockMvc mvc;

    @Autowired
    JwtEncoder jwtEncoder;

    String userToken;

    @BeforeEach
    void setUp() {
        userToken = TestTokens.token(jwtEncoder, "0193a1b2-0000-7000-8000-000000000001", "USER");
    }

    @Nested
    class Authentication {

        @Test
        void shouldReturn401ProblemWhenTokenMissing() throws Exception {
            mvc.perform(get(BASE + "/me"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                    .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                    .andExpect(jsonPath("$.status").value(401))
                    .andExpect(jsonPath("$.type").value("/problems/unauthorized"))
                    .andExpect(jsonPath("$.instance").value(BASE + "/me"))
                    .andExpect(jsonPath("$.traceId", notNullValue()));
        }

        @Test
        void shouldReturnTokenExpiredWhenTokenExpired() throws Exception {
            String expired = TestTokens.token(
                    jwtEncoder,
                    TestTokens.ISSUER,
                    "user-1",
                    "USER",
                    Instant.now().minus(Duration.ofHours(2)),
                    Duration.ofMinutes(15));

            mvc.perform(get(BASE + "/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("TOKEN_EXPIRED"));
        }

        @Test
        void shouldRejectTokenFromAnotherIssuer() throws Exception {
            String foreign = TestTokens.token(
                    jwtEncoder, "someone-else", "user-1", "USER", Instant.now(), Duration.ofMinutes(15));

            mvc.perform(get(BASE + "/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + foreign))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        }

        @Test
        void shouldAcceptValidTokenAndExposeSubject() throws Exception {
            mvc.perform(get(BASE + "/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.userId").value("0193a1b2-0000-7000-8000-000000000001"));
        }

        @Test
        void shouldReturn403WhenRoleIsNotAllowed() throws Exception {
            mvc.perform(get(BASE + "/admin").header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }

        @Test
        void shouldAllowAdminRole() throws Exception {
            String adminToken = TestTokens.token(jwtEncoder, "admin-1", "ADMIN");

            mvc.perform(get(BASE + "/admin").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                    .andExpect(status().isOk());
        }
    }

    @Nested
    class Errors {

        @Test
        void shouldReturnFieldErrorsInVietnameseByDefault() throws Exception {
            mvc.perform(post(BASE + "/validate")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\" \",\"code\":\"TOO-LONG\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.title").value("Dữ liệu không hợp lệ"))
                    .andExpect(jsonPath("$.detail").value("Có 2 trường không hợp lệ."))
                    .andExpect(jsonPath("$.errors", hasSize(2)));
        }

        @Test
        void shouldTranslateMessagesWhenAcceptLanguageIsEnglish() throws Exception {
            mvc.perform(post(BASE + "/validate")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
                            .header(HttpHeaders.ACCEPT_LANGUAGE, "en")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.title").value("Invalid data"))
                    .andExpect(jsonPath("$.errors[0].field").value("title"))
                    .andExpect(jsonPath("$.errors[0].message").value("Must not be blank"));
        }

        @Test
        void shouldMapBusinessExceptionToItsStatusAndCode() throws Exception {
            mvc.perform(get(BASE + "/business").header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"))
                    .andExpect(jsonPath("$.title").value("Email đã được sử dụng"))
                    .andExpect(jsonPath("$.detail").value("Có 3 trường không hợp lệ."));
        }

        @Test
        void shouldReturn404ForNotFoundException() throws Exception {
            mvc.perform(get(BASE + "/not-found").header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        }

        @Test
        void shouldReturn404ProblemForUnknownPath() throws Exception {
            mvc.perform(get("/api/v1/does-not-exist").header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                    .andExpect(jsonPath("$.title").value("Không tìm thấy dữ liệu"))
                    .andExpect(jsonPath("$.traceId", notNullValue()));
        }

        @Test
        void shouldReturn405WithHttpStatusCode() throws Exception {
            mvc.perform(post(BASE + "/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken))
                    .andExpect(status().isMethodNotAllowed())
                    .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
        }

        @Test
        void shouldReturnVersionConflictForOptimisticLockFailure() throws Exception {
            mvc.perform(get(BASE + "/conflict").header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));
        }

        @Test
        void shouldHideInternalDetailsForUnexpectedErrors() throws Exception {
            mvc.perform(get(BASE + "/boom").header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                    .andExpect(jsonPath("$.detail").doesNotExist());
        }
    }

    @Nested
    class PublicEndpoints {

        @Test
        void shouldExposeHealthWithoutAuthentication() throws Exception {
            mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        }

        @Test
        void shouldExposeOpenApiSpecWithoutAuthentication() throws Exception {
            mvc.perform(get("/v3/api-docs"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.info.title").value("AI Work Assistant API"));
        }
    }

    @Nested
    class Tracing {

        @Test
        void shouldEchoValidRequestId() throws Exception {
            mvc.perform(get("/actuator/health").header("X-Request-Id", "abc-123-def-456"))
                    .andExpect(header().string("X-Request-Id", "abc-123-def-456"));
        }

        @Test
        void shouldReplaceInvalidRequestId() throws Exception {
            mvc.perform(get("/actuator/health").header("X-Request-Id", "bad id with spaces"))
                    .andExpect(header().string("X-Request-Id", org.hamcrest.Matchers.matchesPattern("[0-9a-f]{32}")));
        }
    }
}
