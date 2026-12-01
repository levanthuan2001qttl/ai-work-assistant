package com.aiworkassistant.user.api;

import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

/** Cài đặt của người dùng dùng cho module khác (nhắc việc, sau này là lập kế hoạch). */
public interface UserPreferences {

    /**
     * @param defaultReminderMinutes số phút nhắc trước hạn mặc định; null = không tự nhắc
     * @param quietHoursStart giờ yên lặng (theo múi giờ người dùng); cả hai null = không có
     * @param locale ngôn ngữ của người dùng (vi, en) để định dạng tin nhắn
     */
    record ReminderPreferences(
            ZoneId zone,
            Integer defaultReminderMinutes,
            LocalTime quietHoursStart,
            LocalTime quietHoursEnd,
            String locale) {

        public boolean hasQuietHours() {
            return quietHoursStart != null && quietHoursEnd != null && !quietHoursStart.equals(quietHoursEnd);
        }
    }

    /** Rỗng nếu người dùng không tồn tại hoặc không còn hoạt động. */
    Optional<ReminderPreferences> reminderPreferences(UUID userId);
}
