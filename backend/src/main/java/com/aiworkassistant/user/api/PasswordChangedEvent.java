package com.aiworkassistant.user.api;

import java.util.UUID;

/**
 * Phát ra khi người dùng đổi mật khẩu. Module auth lắng nghe để thu hồi các phiên khác.
 *
 * @param keepSessionId phiên hiện tại cần giữ lại (null = thu hồi tất cả)
 */
public record PasswordChangedEvent(UUID userId, UUID keepSessionId) {}
