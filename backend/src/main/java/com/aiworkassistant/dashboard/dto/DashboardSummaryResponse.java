package com.aiworkassistant.dashboard.dto;

import java.util.List;

/** Số liệu tổng quan (docs/API.md §3.5). "Hôm nay" và các ngày tính theo múi giờ của người dùng. */
public record DashboardSummaryResponse(
        DashboardCountsResponse counts, long completedLast7Days, List<DailyCompletionResponse> completedByDay) {}
