package com.aiworkassistant.user.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

/** Cài đặt cá nhân (bảng {@code user_settings}, quan hệ 1–1 với users). */
@Entity
@Table(name = "user_settings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserSettings {

    /** Số phút nhắc trước hạn mặc định cho tài khoản mới (FR-REM-02). */
    public static final int DEFAULT_REMINDER_MINUTES = 30;

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "work_start_time", nullable = false)
    private LocalTime workStartTime;

    @Column(name = "work_end_time", nullable = false)
    private LocalTime workEndTime;

    /** Ngày làm việc theo ISO: 1 = Thứ Hai ... 7 = Chủ Nhật. */
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "work_days", nullable = false, columnDefinition = "smallint[]")
    private short[] workDays;

    @Column(name = "default_reminder_minutes")
    private Integer defaultReminderMinutes;

    @Column(name = "quiet_hours_start")
    private LocalTime quietHoursStart;

    @Column(name = "quiet_hours_end")
    private LocalTime quietHoursEnd;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static UserSettings defaultsFor(UUID userId) {
        UserSettings settings = new UserSettings();
        settings.userId = userId;
        settings.workStartTime = LocalTime.of(8, 30);
        settings.workEndTime = LocalTime.of(17, 30);
        settings.workDays = new short[] {1, 2, 3, 4, 5};
        settings.defaultReminderMinutes = DEFAULT_REMINDER_MINUTES;
        return settings;
    }

    public void update(
            LocalTime workStartTime,
            LocalTime workEndTime,
            short[] workDays,
            Integer defaultReminderMinutes,
            LocalTime quietHoursStart,
            LocalTime quietHoursEnd) {
        this.workStartTime = workStartTime;
        this.workEndTime = workEndTime;
        this.workDays = workDays.clone();
        this.defaultReminderMinutes = defaultReminderMinutes;
        this.quietHoursStart = quietHoursStart;
        this.quietHoursEnd = quietHoursEnd;
    }

    public short[] getWorkDays() {
        return workDays.clone();
    }
}
