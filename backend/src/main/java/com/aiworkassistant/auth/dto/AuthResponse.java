package com.aiworkassistant.auth.dto;

import com.aiworkassistant.user.api.UserResponse;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Kết quả đăng ký/đăng nhập/refresh (docs/API.md §3.1). {@code refreshToken} chỉ có với mobile; web nhận refresh
 * token qua cookie HttpOnly.
 */
public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        UserResponse user,

        @Schema(nullable = true, description = "Chỉ trả về cho mobile (X-Client-Type: mobile)")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        String refreshToken) {

    public static AuthResponse of(String accessToken, long expiresIn, UserResponse user, String refreshToken) {
        return new AuthResponse(accessToken, "Bearer", expiresIn, user, refreshToken);
    }

    @Override
    public String toString() {
        return "AuthResponse[user=" + user.id() + "]";
    }
}
