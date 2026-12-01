package com.aiworkassistant.common.security;

import java.util.UUID;

/**
 * Người dùng hiện tại, lấy từ access token. Khai báo làm tham số trong controller để nhận tự động.
 *
 * @param id userId (claim {@code sub})
 * @param sessionId id phiên đăng nhập = refresh token family (claim {@code sid}); có thể null với token cũ
 * @param role vai trò (claim {@code role})
 */
public record AuthUser(UUID id, UUID sessionId, String role) {}
