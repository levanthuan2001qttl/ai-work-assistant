package com.aiworkassistant.task.service;

import com.aiworkassistant.task.api.TaskOverview;
import com.aiworkassistant.task.domain.TaskStatus;
import com.aiworkassistant.task.dto.TaskSummaryResponse;
import com.aiworkassistant.task.mapper.TaskMapper;
import com.aiworkassistant.task.repository.TaskRepository;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Truy vấn số liệu tổng hợp về task. Đếm và nhóm theo ngày bằng SQL thuần (docs/Database.md §6). */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TaskOverviewService implements TaskOverview {

    private final JdbcClient jdbc;
    private final TaskRepository tasks;
    private final TaskMapper mapper;

    @Override
    public OpenCounts countOpen(UUID userId, Instant now, Instant dayStart, Instant dayEnd) {
        return jdbc.sql("""
                        select
                          count(*) filter (where status = 'TODO')                       as todo,
                          count(*) filter (where status = 'IN_PROGRESS')                as in_progress,
                          count(*) filter (where due_at < :now)                         as overdue,
                          count(*) filter (where due_at >= :dayStart and due_at < :dayEnd) as due_today
                        from tasks
                        where user_id = :userId and deleted_at is null and status in ('TODO', 'IN_PROGRESS')
                        """)
                .param("userId", userId)
                .param("now", Timestamp.from(now))
                .param("dayStart", Timestamp.from(dayStart))
                .param("dayEnd", Timestamp.from(dayEnd))
                .query((rs, row) -> new OpenCounts(
                        rs.getLong("todo"), rs.getLong("in_progress"), rs.getLong("overdue"), rs.getLong("due_today")))
                .single();
    }

    @Override
    public List<DailyCount> completedPerDay(UUID userId, LocalDate from, LocalDate to, ZoneId zone) {
        Instant start = from.atStartOfDay(zone).toInstant();
        Instant end = to.plusDays(1).atStartOfDay(zone).toInstant();
        Map<LocalDate, Long> counts = new HashMap<>();
        jdbc.sql("""
                        select (completed_at at time zone :zone)::date as day, count(*) as cnt
                        from tasks
                        where user_id = :userId and deleted_at is null and status = 'DONE'
                          and completed_at >= :start and completed_at < :end
                        group by day
                        """)
                .param("userId", userId)
                .param("zone", zone.getId())
                .param("start", Timestamp.from(start))
                .param("end", Timestamp.from(end))
                .query((rs, row) -> counts.put(rs.getObject("day", LocalDate.class), rs.getLong("cnt")))
                .list();
        return from.datesUntil(to.plusDays(1))
                .map(day -> new DailyCount(day, counts.getOrDefault(day, 0L)))
                .toList();
    }

    @Override
    public List<TaskSummaryResponse> openDueBefore(UUID userId, Instant end, Instant now, int limit) {
        return tasks.findDueBefore(userId, TaskStatus.OPEN, end, Limit.of(limit)).stream()
                .map(task -> mapper.toSummary(task, now))
                .toList();
    }

    @Override
    public List<TaskSummaryResponse> openDueBetween(UUID userId, Instant from, Instant to, Instant now, int limit) {
        return tasks.findDueBetween(userId, TaskStatus.OPEN, from, to, Limit.of(limit)).stream()
                .map(task -> mapper.toSummary(task, now))
                .toList();
    }
}
