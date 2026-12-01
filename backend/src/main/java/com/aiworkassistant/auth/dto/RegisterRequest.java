package com.aiworkassistant.auth.dto;

import com.aiworkassistant.common.validation.PasswordPolicy;
import com.aiworkassistant.common.validation.ValidTimeZone;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** {@code timezone} và {@code locale} có thể bỏ trống (mặc định Asia/Ho_Chi_Minh, vi). */
public record RegisterRequest(
        @NotBlank @Email @Size(max = 255) String email,

        @NotNull @Pattern(regexp = PasswordPolicy.PATTERN, message = PasswordPolicy.MESSAGE)
        String password,

        @NotBlank @Size(max = 100) String fullName,
        @ValidTimeZone String timezone,

        @Pattern(regexp = "vi|en", message = "{validation.locale.invalid}")
        String locale) {

    @Override
    public String toString() {
        return "RegisterRequest[email=" + email + ", fullName=" + fullName + "]";
    }
}
