package com.aiworkassistant.auth.service;

import java.time.Instant;
import java.util.UUID;

/**
 * Refresh token vừa phát hành. {@code rawToken} chỉ tồn tại trong bộ nhớ để gửi cho client, không được lưu hay
 * ghi log.
 */
public record IssuedRefreshToken(String rawToken, UUID userId, UUID sessionId, Instant expiresAt) {

    @Override
    public String toString() {
        return "IssuedRefreshToken[userId=" + userId + ", sessionId=" + sessionId + ", expiresAt=" + expiresAt + "]";
    }
}
