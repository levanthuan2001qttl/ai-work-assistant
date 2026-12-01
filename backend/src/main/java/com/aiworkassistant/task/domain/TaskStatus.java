package com.aiworkassistant.task.domain;

import java.util.EnumSet;
import java.util.Set;

/** Trạng thái task và quy tắc chuyển trạng thái (docs/API.md — Quy tắc chuyển trạng thái task). */
public enum TaskStatus {
    TODO,
    IN_PROGRESS,
    DONE,
    CANCELLED;

    /** Trạng thái "còn mở": chưa xong và chưa hủy. */
    public static final Set<TaskStatus> OPEN = EnumSet.of(TODO, IN_PROGRESS);

    public boolean isOpen() {
        return OPEN.contains(this);
    }

    public boolean canTransitionTo(TaskStatus target) {
        return switch (this) {
            case TODO -> target == IN_PROGRESS || target == DONE || target == CANCELLED;
            case IN_PROGRESS -> target == TODO || target == DONE || target == CANCELLED;
            case DONE -> target == TODO || target == IN_PROGRESS;
            case CANCELLED -> target == TODO;
        };
    }
}
