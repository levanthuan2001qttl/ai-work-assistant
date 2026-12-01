package com.aiworkassistant.task.dto;

import com.aiworkassistant.task.domain.TaskStatus;
import jakarta.validation.constraints.NotNull;

public record ChangeTaskStatusRequest(@NotNull TaskStatus status) {}
