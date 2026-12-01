package com.aiworkassistant.task.api;

import com.aiworkassistant.task.dto.TaskSummaryResponse;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/** API công khai của module task cho các module chỉ đọc số liệu (dashboard, sau này là báo cáo, thống kê). */
public interface TaskOverview {

    /** Số task còn mở theo trạng thái, số quá hạn, số đến hạn trong khoảng [dayStart, dayEnd). */
    record OpenCounts(long todo, long inProgress, long overdue, long dueToday) {}

    record DailyCount(LocalDate date, long count) {}

    OpenCounts countOpen(UUID userId, Instant now, Instant dayStart, Instant dayEnd);

    /** Số task hoàn thành theo từng ngày (tính theo {@code zone}) trong khoảng ngày [from, to], đủ mọi ngày. */
    List<DailyCount> completedPerDay(UUID userId, LocalDate from, LocalDate to, ZoneId zone);

    /** Task còn mở có hạn trước {@code end} (gồm cả quá hạn), hạn sớm nhất trước. */
    List<TaskSummaryResponse> openDueBefore(UUID userId, Instant end, Instant now, int limit);

    /** Task còn mở có hạn trong [from, to), hạn sớm nhất trước. */
    List<TaskSummaryResponse> openDueBetween(UUID userId, Instant from, Instant to, Instant now, int limit);
}
