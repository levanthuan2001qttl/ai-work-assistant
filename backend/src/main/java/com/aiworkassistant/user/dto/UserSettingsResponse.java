package com.aiworkassistant.user.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalTime;
import java.util.List;

public record UserSettingsResponse(
        @JsonFormat(pattern = "HH:mm") LocalTime workStartTime,
        @JsonFormat(pattern = "HH:mm") LocalTime workEndTime,
        List<Integer> workDays,
        @Schema(nullable = true) Integer defaultReminderMinutes,

        @Schema(nullable = true) @JsonFormat(pattern = "HH:mm")
        LocalTime quietHoursStart,

        @Schema(nullable = true) @JsonFormat(pattern = "HH:mm")
        LocalTime quietHoursEnd) {}
