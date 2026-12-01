package com.aiworkassistant.dashboard.controller;

import com.aiworkassistant.common.security.AuthUser;
import com.aiworkassistant.dashboard.dto.DashboardSummaryResponse;
import com.aiworkassistant.dashboard.service.DashboardService;
import com.aiworkassistant.task.dto.TaskSummaryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Trang Tổng quan (docs/API.md §3.5). */
@Tag(name = "Dashboard")
@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @Operation(summary = "Số liệu tổng quan và số việc hoàn thành 7 ngày gần nhất")
    @GetMapping("/summary")
    public DashboardSummaryResponse summary(AuthUser user) {
        return dashboardService.summary(user.id());
    }

    @Operation(summary = "Việc hôm nay: quá hạn và đến hạn trong hôm nay")
    @GetMapping("/today")
    public List<TaskSummaryResponse> today(AuthUser user) {
        return dashboardService.today(user.id());
    }

    @Operation(summary = "Việc sắp tới trong N ngày (không gồm hôm nay)")
    @GetMapping("/upcoming")
    public List<TaskSummaryResponse> upcoming(
            AuthUser user, @RequestParam(defaultValue = "7") @Min(1) @Max(30) int days) {
        return dashboardService.upcoming(user.id(), days);
    }
}
