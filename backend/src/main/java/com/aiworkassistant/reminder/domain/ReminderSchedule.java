package com.aiworkassistant.reminder.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

/** Quy tắc thời gian của lời nhắc: giờ yên lặng và lịch thử lại. Không phụ thuộc Spring để dễ kiểm thử. */
public final class ReminderSchedule {

    /** Chờ trước lần thử lại thứ 1, 2, 3 (docs/Architecture.md §4.1). */
    public static final List<Duration> RETRY_BACKOFF =
            List.of(Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(15));

    /** Lần gửi đầu + số lần thử lại. */
    public static final int MAX_ATTEMPTS = RETRY_BACKOFF.size() + 1;

    private ReminderSchedule() {}

    /**
     * Thời điểm được phép gửi: chính {@code at}, hoặc cuối giờ yên lặng nếu {@code at} rơi vào giờ yên lặng.
     * Khung qua đêm (ví dụ 22:00–07:00) được hỗ trợ; {@code start == end} hoặc thiếu một đầu = không có giờ yên lặng.
     */
    public static Instant deliveryTime(Instant at, ZoneId zone, LocalTime quietStart, LocalTime quietEnd) {
        return quietHoursEnd(at, zone, quietStart, quietEnd).orElse(at);
    }

    /** Cuối khung giờ yên lặng đang chứa {@code at}; rỗng nếu {@code at} không nằm trong giờ yên lặng. */
    public static Optional<Instant> quietHoursEnd(Instant at, ZoneId zone, LocalTime start, LocalTime end) {
        if (start == null || end == null || start.equals(end)) {
            return Optional.empty();
        }
        ZonedDateTime local = at.atZone(zone);
        LocalTime time = local.toLocalTime();
        LocalDate date = local.toLocalDate();
        if (start.isBefore(end)) {
            // Cùng ngày, ví dụ 12:00–13:30
            boolean quiet = !time.isBefore(start) && time.isBefore(end);
            return quiet ? Optional.of(endOf(date, end, zone)) : Optional.empty();
        }
        // Qua đêm, ví dụ 22:00–07:00
        if (!time.isBefore(start)) {
            return Optional.of(endOf(date.plusDays(1), end, zone));
        }
        if (time.isBefore(end)) {
            return Optional.of(endOf(date, end, zone));
        }
        return Optional.empty();
    }

    /**
     * Thời điểm thử lại sau lần gửi lỗi thứ {@code failedAttempts} (tính từ 1); rỗng = đã hết lượt, chuyển FAILED.
     */
    public static Optional<Instant> retryAt(int failedAttempts, Instant now) {
        if (failedAttempts < 1 || failedAttempts >= MAX_ATTEMPTS) {
            return Optional.empty();
        }
        return Optional.of(now.plus(RETRY_BACKOFF.get(failedAttempts - 1)));
    }

    /** Giờ lệch DST không tồn tại (ví dụ 02:30 ngày chuyển giờ) được đẩy về sau theo ZonedDateTime.of. */
    private static Instant endOf(LocalDate date, LocalTime end, ZoneId zone) {
        return ZonedDateTime.of(date, end, zone).toInstant();
    }
}
