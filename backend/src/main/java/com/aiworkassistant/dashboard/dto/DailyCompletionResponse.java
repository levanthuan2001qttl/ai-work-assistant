package com.aiworkassistant.dashboard.dto;

import java.time.LocalDate;

/** Số task hoàn thành trong một ngày (theo múi giờ người dùng). */
public record DailyCompletionResponse(LocalDate date, long count) {}
