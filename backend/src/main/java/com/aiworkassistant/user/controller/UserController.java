package com.aiworkassistant.user.controller;

import com.aiworkassistant.common.security.AuthUser;
import com.aiworkassistant.user.api.UserResponse;
import com.aiworkassistant.user.dto.ChangePasswordRequest;
import com.aiworkassistant.user.dto.DeleteAccountRequest;
import com.aiworkassistant.user.dto.UpdateProfileRequest;
import com.aiworkassistant.user.dto.UserSettingsRequest;
import com.aiworkassistant.user.dto.UserSettingsResponse;
import com.aiworkassistant.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Hồ sơ và cài đặt của người dùng hiện tại (docs/API.md §3.2). */
@Tag(name = "Users")
@RestController
@RequestMapping("/api/v1/users/me")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @Operation(summary = "Lấy hồ sơ")
    @GetMapping
    public UserResponse getProfile(AuthUser user) {
        return userService.getProfile(user.id());
    }

    @Operation(summary = "Cập nhật hồ sơ (họ tên, múi giờ, ngôn ngữ)")
    @PutMapping
    public UserResponse updateProfile(AuthUser user, @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(user.id(), request);
    }

    @Operation(summary = "Đổi mật khẩu; các phiên đăng nhập khác bị thu hồi")
    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(AuthUser user, @Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(user.id(), user.sessionId(), request);
    }

    @Operation(summary = "Lấy cài đặt")
    @GetMapping("/settings")
    public UserSettingsResponse getSettings(AuthUser user) {
        return userService.getSettings(user.id());
    }

    @Operation(summary = "Cập nhật cài đặt")
    @PutMapping("/settings")
    public UserSettingsResponse updateSettings(AuthUser user, @Valid @RequestBody UserSettingsRequest request) {
        return userService.updateSettings(user.id(), request);
    }

    @Operation(summary = "Xóa tài khoản và toàn bộ dữ liệu")
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(AuthUser user, @Valid @RequestBody DeleteAccountRequest request) {
        userService.deleteAccount(user.id(), request.password());
    }
}
