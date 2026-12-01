package com.aiworkassistant.user.dto;

import com.aiworkassistant.common.validation.ValidTimeZone;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @NotBlank @Size(max = 100) String fullName,
        @NotNull @ValidTimeZone String timezone,

        @NotNull @Pattern(regexp = "vi|en", message = "{validation.locale.invalid}")
        String locale) {}
