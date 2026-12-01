package com.aiworkassistant.auth.controller;

import com.aiworkassistant.auth.config.RefreshCookieProperties;
import com.aiworkassistant.auth.dto.AuthResponse;
import com.aiworkassistant.auth.dto.LoginRequest;
import com.aiworkassistant.auth.dto.RefreshRequest;
import com.aiworkassistant.auth.dto.RegisterRequest;
import com.aiworkassistant.auth.service.AuthService;
import com.aiworkassistant.auth.service.AuthService.AuthResult;
import com.aiworkassistant.common.web.ClientInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.WebUtils;

/**
 * Xác thực (docs/API.md §3.1). Web nhận refresh token qua cookie HttpOnly; mobile gửi header
 * {@code X-Client-Type: mobile} và nhận/gửi refresh token trong body.
 */
@Tag(name = "Auth")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    static final String CLIENT_TYPE_HEADER = "X-Client-Type";

    private final AuthService authService;
    private final RefreshCookieProperties cookieProperties;
    private final Clock clock;

    @Operation(summary = "Đăng ký tài khoản và đăng nhập luôn")
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request, HttpServletRequest http) {
        AuthResult result = authService.register(request, ClientInfo.from(http));
        return respond(HttpStatus.CREATED, result, isMobile(http));
    }

    @Operation(summary = "Đăng nhập bằng email và mật khẩu")
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        AuthResult result = authService.login(request, ClientInfo.from(http));
        return respond(HttpStatus.OK, result, isMobile(http));
    }

    @Operation(summary = "Lấy access token mới; refresh token cũ hết hiệu lực")
    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            @RequestBody(required = false) RefreshRequest body, HttpServletRequest http) {
        AuthResult result = authService.refresh(readRefreshToken(body, http), ClientInfo.from(http));
        return respond(HttpStatus.OK, result, isMobile(http));
    }

    @Operation(summary = "Đăng xuất: thu hồi phiên hiện tại")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestBody(required = false) RefreshRequest body, HttpServletRequest http) {
        authService.logout(readRefreshToken(body, http));
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString())
                .build();
    }

    private ResponseEntity<AuthResponse> respond(HttpStatus status, AuthResult result, boolean mobile) {
        String bodyToken = mobile ? result.refreshToken().rawToken() : null;
        AuthResponse body = AuthResponse.of(result.accessToken(), result.expiresIn(), result.user(), bodyToken);
        ResponseEntity.BodyBuilder builder = ResponseEntity.status(status);
        if (status == HttpStatus.CREATED) {
            builder.location(URI.create("/api/v1/users/me"));
        }
        if (!mobile) {
            Duration maxAge =
                    Duration.between(clock.instant(), result.refreshToken().expiresAt());
            builder.header(
                    HttpHeaders.SET_COOKIE,
                    cookie(result.refreshToken().rawToken(), maxAge).toString());
        }
        return builder.body(body);
    }

    private ResponseCookie cookie(String value, Duration maxAge) {
        return ResponseCookie.from(cookieProperties.name(), value)
                .httpOnly(true)
                .secure(cookieProperties.secure())
                .sameSite(cookieProperties.sameSite())
                .path(cookieProperties.path())
                .maxAge(maxAge)
                .build();
    }

    private String readRefreshToken(RefreshRequest body, HttpServletRequest http) {
        if (isMobile(http)) {
            return body != null ? body.refreshToken() : null;
        }
        Cookie cookie = WebUtils.getCookie(http, cookieProperties.name());
        return cookie != null ? cookie.getValue() : null;
    }

    private static boolean isMobile(HttpServletRequest http) {
        return "mobile".equalsIgnoreCase(http.getHeader(CLIENT_TYPE_HEADER));
    }
}
