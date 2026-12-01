package com.aiworkassistant.dashboard.service;

import com.aiworkassistant.dashboard.dto.DailyCompletionResponse;
import com.aiworkassistant.dashboard.dto.DashboardCountsResponse;
import com.aiworkassistant.dashboard.dto.DashboardSummaryResponse;
import com.aiworkassistant.task.api.TaskOverview;
import com.aiworkassistant.task.dto.TaskSummaryResponse;
import com.aiworkassistant.user.api.UserAccounts;
import com.aiworkassistant.user.api.UserResponse;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Tổng hợp số liệu cho trang Tổng quan (FR-DASH-01 → 04). */
@Service
@RequiredArgsConstructor
public class DashboardService {

    static final int CHART_DAYS = 7;
    static final int LIST_LIMIT = 50;

    private final TaskOverview taskOverview;
    private final UserAccounts userAccounts;
    private final Clock clock;

    public DashboardSummaryResponse summary(UUID userId) {
        Instant now = clock.instant();
        ZoneId zone = zoneOf(userId);
        LocalDate today = LocalDate.ofInstant(now, zone);

        TaskOverview.OpenCounts counts =
                taskOverview.countOpen(userId, now, startOf(today, zone), startOf(today.plusDays(1), zone));
        List<DailyCompletionResponse> byDay =
                taskOverview.completedPerDay(userId, today.minusDays(CHART_DAYS - 1L), today, zone).stream()
                        .map(day -> new DailyCompletionResponse(day.date(), day.count()))
                        .toList();

        return new DashboardSummaryResponse(
                new DashboardCountsResponse(counts.todo(), counts.inProgress(), counts.overdue(), counts.dueToday()),
                byDay.stream().mapToLong(DailyCompletionResponse::count).sum(),
                byDay);
    }

    /** Việc cần làm hôm nay: quá hạn (lên đầu) và đến hạn trước hết ngày hôm nay. */
    public List<TaskSummaryResponse> today(UUID userId) {
        Instant now = clock.instant();
        ZoneId zone = zoneOf(userId);
        LocalDate today = LocalDate.ofInstant(now, zone);
        return taskOverview.openDueBefore(userId, startOf(today.plusDays(1), zone), now, LIST_LIMIT);
    }

    /** Việc đến hạn trong {@code days} ngày tới, không gồm hôm nay. */
    public List<TaskSummaryResponse> upcoming(UUID userId, int days) {
        Instant now = clock.instant();
        ZoneId zone = zoneOf(userId);
        LocalDate tomorrow = LocalDate.ofInstant(now, zone).plusDays(1);
        return taskOverview.openDueBetween(
                userId, startOf(tomorrow, zone), startOf(tomorrow.plusDays(days), zone), now, LIST_LIMIT);
    }

    private ZoneId zoneOf(UUID userId) {
        String zone =
                userAccounts.findActiveById(userId).map(UserResponse::timezone).orElse(UserAccounts.DEFAULT_TIMEZONE);
        try {
            return ZoneId.of(zone);
        } catch (DateTimeException ex) {
            return ZoneId.of(UserAccounts.DEFAULT_TIMEZONE);
        }
    }

    private static Instant startOf(LocalDate day, ZoneId zone) {
        return day.atStartOfDay(zone).toInstant();
    }
}
