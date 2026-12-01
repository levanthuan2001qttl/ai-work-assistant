package com.aiworkassistant.user.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalTime;
import java.util.List;

/** Cập nhật cài đặt (docs/API.md §3.2). Giờ dạng {@code HH:mm} theo múi giờ của người dùng. */
public record UserSettingsRequest(
        @NotNull @JsonFormat(pattern = "HH:mm") LocalTime workStartTime,
        @NotNull @JsonFormat(pattern = "HH:mm") LocalTime workEndTime,

        @NotEmpty
        List<
                        @NotNull @Min(value = 1, message = "{validation.work-days.invalid}")
                        @Max(value = 7, message = "{validation.work-days.invalid}") Integer>
                workDays,

        @Positive @Max(1440) Integer defaultReminderMinutes,
        @JsonFormat(pattern = "HH:mm") LocalTime quietHoursStart,
        @JsonFormat(pattern = "HH:mm") LocalTime quietHoursEnd) {

    @JsonIgnore
    @AssertTrue(message = "{validation.work-hours.invalid}")
    public boolean isWorkHoursValid() {
        return workStartTime == null || workEndTime == null || workStartTime.isBefore(workEndTime);
    }

    /** Giờ yên lặng: nhập cả hai hoặc bỏ trống cả hai (được phép qua nửa đêm, ví dụ 22:00 → 07:00). */
    @JsonIgnore
    @AssertTrue(message = "{validation.quiet-hours.invalid}")
    public boolean isQuietHoursValid() {
        return (quietHoursStart == null) == (quietHoursEnd == null);
    }
}
