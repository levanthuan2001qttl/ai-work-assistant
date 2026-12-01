package com.aiworkassistant.auth.dto;

/** Body của /auth/refresh và /auth/logout cho mobile (header {@code X-Client-Type: mobile}). Web dùng cookie. */
public record RefreshRequest(String refreshToken) {

    @Override
    public String toString() {
        return "RefreshRequest[***]";
    }
}
