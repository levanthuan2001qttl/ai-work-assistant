package com.aiworkassistant.reminder.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ReminderScheduleTest {

    static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh"); // UTC+7, không có giờ mùa hè
    static final LocalTime T22 = LocalTime.of(22, 0);
    static final LocalTime T07 = LocalTime.of(7, 0);

    /** Giờ Việt Nam → UTC. */
    static Instant vn(String localDateTime) {
        return java.time.LocalDateTime.parse(localDateTime).atZone(VN).toInstant();
    }

    @Nested
    class QuietHours {

        @Test
        void overnightWindowBeforeMidnightEndsNextMorning() {
            assertThat(ReminderSchedule.quietHoursEnd(vn("2026-12-03T23:15"), VN, T22, T07))
                    .contains(vn("2026-12-04T07:00"));
        }

        @Test
        void overnightWindowAfterMidnightEndsSameMorning() {
            assertThat(ReminderSchedule.quietHoursEnd(vn("2026-12-04T02:00"), VN, T22, T07))
                    .contains(vn("2026-12-04T07:00"));
        }

        @Test
        void boundariesAreStartInclusiveEndExclusive() {
            assertThat(ReminderSchedule.quietHoursEnd(vn("2026-12-03T22:00"), VN, T22, T07))
                    .isPresent();
            assertThat(ReminderSchedule.quietHoursEnd(vn("2026-12-04T07:00"), VN, T22, T07))
                    .isEmpty();
            assertThat(ReminderSchedule.quietHoursEnd(vn("2026-12-03T21:59"), VN, T22, T07))
                    .isEmpty();
        }

        @Test
        void sameDayWindow() {
            LocalTime noon = LocalTime.NOON;
            LocalTime end = LocalTime.of(13, 30);
            assertThat(ReminderSchedule.quietHoursEnd(vn("2026-12-03T12:45"), VN, noon, end))
                    .contains(vn("2026-12-03T13:30"));
            assertThat(ReminderSchedule.quietHoursEnd(vn("2026-12-03T14:00"), VN, noon, end))
                    .isEmpty();
            assertThat(ReminderSchedule.quietHoursEnd(vn("2026-12-03T11:59"), VN, noon, end))
                    .isEmpty();
        }

        @Test
        void missingOrEmptyWindowMeansNoQuietHours() {
            Instant at = vn("2026-12-03T23:00");
            assertThat(ReminderSchedule.quietHoursEnd(at, VN, null, T07)).isEmpty();
            assertThat(ReminderSchedule.quietHoursEnd(at, VN, T22, null)).isEmpty();
            assertThat(ReminderSchedule.quietHoursEnd(at, VN, T22, T22)).isEmpty();
            assertThat(ReminderSchedule.deliveryTime(at, VN, null, null)).isEqualTo(at);
        }

        @Test
        void deliveryTimeIsShiftedOnlyInsideQuietHours() {
            assertThat(ReminderSchedule.deliveryTime(vn("2026-12-03T23:00"), VN, T22, T07))
                    .isEqualTo(vn("2026-12-04T07:00"));
            assertThat(ReminderSchedule.deliveryTime(vn("2026-12-03T09:00"), VN, T22, T07))
                    .isEqualTo(vn("2026-12-03T09:00"));
        }

        @Test
        void endInsideDaylightSavingGapMovesForward() {
            // New York 2026-03-08: 02:00 → 03:00, giờ 02:30 không tồn tại
            ZoneId ny = ZoneId.of("America/New_York");
            Instant at =
                    java.time.LocalDateTime.parse("2026-03-08T01:00").atZone(ny).toInstant();
            Instant end = ReminderSchedule.quietHoursEnd(at, ny, T22, LocalTime.of(2, 30))
                    .orElseThrow();
            assertThat(end.atZone(ny).toLocalTime()).isEqualTo(LocalTime.of(3, 30));
        }
    }

    @Nested
    class Retry {

        static final Instant NOW = Instant.parse("2026-12-03T03:00:00Z");

        @Test
        void shouldBackOffOneFiveFifteenMinutesThenGiveUp() {
            assertThat(ReminderSchedule.retryAt(1, NOW)).contains(NOW.plusSeconds(60));
            assertThat(ReminderSchedule.retryAt(2, NOW)).contains(NOW.plusSeconds(5 * 60));
            assertThat(ReminderSchedule.retryAt(3, NOW)).contains(NOW.plusSeconds(15 * 60));
            assertThat(ReminderSchedule.retryAt(4, NOW)).isEmpty();
            assertThat(ReminderSchedule.MAX_ATTEMPTS).isEqualTo(4);
        }

        @Test
        void shouldRejectInvalidAttemptNumber() {
            assertThat(ReminderSchedule.retryAt(0, NOW)).isEmpty();
        }
    }
}
