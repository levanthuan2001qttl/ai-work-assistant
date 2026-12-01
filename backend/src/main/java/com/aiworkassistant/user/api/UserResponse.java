package com.aiworkassistant.user.api;

import com.aiworkassistant.user.domain.UserRole;
import java.time.Instant;
import java.util.UUID;

/** Thông tin người dùng trả về cho client (docs/API.md §3.2). Dùng chung cho module auth. */
public record UserResponse(
        UUID id, String email, String fullName, String timezone, String locale, UserRole role, Instant createdAt) {}
