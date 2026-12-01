package com.aiworkassistant.dashboard.dto;

/**
 * Đếm task còn mở. {@code overdue}: đã qua hạn; {@code dueToday}: hạn trong hôm nay (một task có thể vừa quá hạn
 * vừa đến hạn hôm nay).
 */
public record DashboardCountsResponse(long todo, long inProgress, long overdue, long dueToday) {}
