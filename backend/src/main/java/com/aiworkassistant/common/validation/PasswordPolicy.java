package com.aiworkassistant.common.validation;

/** Quy tắc mật khẩu (FR-AUTH-01): 8–64 ký tự, có ít nhất một chữ cái và một chữ số. */
public final class PasswordPolicy {

    public static final String PATTERN = "^(?=.*\\p{L})(?=.*\\d).{8,64}$";
    public static final String MESSAGE = "{validation.password.weak}";

    private PasswordPolicy() {}
}
