package com.aiworkassistant.user.api;

/** Dữ liệu tạo tài khoản. {@code timezone}, {@code locale} có thể null (dùng mặc định). */
public record NewUserAccount(String email, String rawPassword, String fullName, String timezone, String locale) {}
