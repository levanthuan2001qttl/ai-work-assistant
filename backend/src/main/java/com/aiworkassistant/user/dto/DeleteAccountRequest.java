package com.aiworkassistant.user.dto;

import jakarta.validation.constraints.NotBlank;

/** Xác nhận xóa tài khoản bằng mật khẩu hiện tại. */
public record DeleteAccountRequest(@NotBlank String password) {}
