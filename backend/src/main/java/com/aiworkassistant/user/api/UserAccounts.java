package com.aiworkassistant.user.api;

import java.util.Optional;
import java.util.UUID;

/**
 * API công khai của module user cho các module khác (auth). Mật khẩu chỉ được xử lý bên trong module user.
 */
public interface UserAccounts {

    /** Múi giờ mặc định khi người dùng chưa chọn. */
    String DEFAULT_TIMEZONE = "Asia/Ho_Chi_Minh";

    /**
     * Tạo tài khoản cùng cài đặt mặc định.
     *
     * @throws com.aiworkassistant.common.exception.BusinessException EMAIL_ALREADY_EXISTS
     */
    UserResponse register(NewUserAccount account);

    /**
     * Kiểm tra email + mật khẩu, ghi nhận thời điểm đăng nhập.
     *
     * @throws com.aiworkassistant.common.exception.BusinessException INVALID_CREDENTIALS hoặc ACCOUNT_LOCKED
     */
    UserResponse authenticate(String email, String rawPassword);

    /** Người dùng còn tồn tại và đang hoạt động. */
    Optional<UserResponse> findActiveById(UUID userId);

    static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
