package com.aiworkassistant.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Tiện ích đăng ký/đăng nhập trong integration test. */
public final class AuthFlow {

    public static final String PASSWORD = "Secret123";
    public static final String COOKIE = "refresh_token";

    public record Session(String userId, String email, String accessToken, Cookie refreshCookie) {
        public String bearer() {
            return "Bearer " + accessToken;
        }
    }

    private AuthFlow() {}

    public static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    /** IP ngẫu nhiên để giới hạn đăng ký/đăng nhập của các test không ảnh hưởng nhau. */
    public static MockHttpServletRequestBuilder fromRandomIp(MockHttpServletRequestBuilder builder) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        String ip = "10." + r.nextInt(256) + "." + r.nextInt(256) + "." + r.nextInt(1, 255);
        return builder.with(request -> {
            request.setRemoteAddr(ip);
            return request;
        });
    }

    public static String registerJson(String email, String password) {
        return """
                {"email":"%s","password":"%s","fullName":"Test User","timezone":"Asia/Ho_Chi_Minh"}
                """.formatted(email, password);
    }

    public static String loginJson(String email, String password) {
        return """
                {"email":"%s","password":"%s"}
                """.formatted(email, password);
    }

    public static Session register(MockMvc mvc) throws Exception {
        String email = uniqueEmail();
        MvcResult result = mvc.perform(fromRandomIp(post("/api/v1/auth/register"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(email, PASSWORD)))
                .andReturn();
        return toSession(result, email);
    }

    public static Session login(MockMvc mvc, String email, String password) throws Exception {
        MvcResult result = mvc.perform(fromRandomIp(post("/api/v1/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(email, password)))
                .andReturn();
        return toSession(result, email);
    }

    public static Session toSession(MvcResult result, String email) throws Exception {
        int status = result.getResponse().getStatus();
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        if (status >= 300) {
            throw new IllegalStateException("Auth failed with " + status + ": " + body);
        }
        return new Session(
                JsonPath.read(body, "$.user.id"),
                email,
                JsonPath.read(body, "$.accessToken"),
                result.getResponse().getCookie(COOKIE));
    }

    public static String sha256(String raw) throws Exception {
        return HexFormat.of()
                .formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
    }
}
