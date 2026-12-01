package com.aiworkassistant.task.domain;

import static com.aiworkassistant.task.domain.TaskStatus.CANCELLED;
import static com.aiworkassistant.task.domain.TaskStatus.DONE;
import static com.aiworkassistant.task.domain.TaskStatus.IN_PROGRESS;
import static com.aiworkassistant.task.domain.TaskStatus.TODO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aiworkassistant.common.exception.BusinessException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TaskTest {

    private static final Instant T1 = Instant.parse("2026-12-01T01:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-01T02:00:00Z");

    private static Task newTask() {
        return Task.create(UUID.randomUUID(), "  Viết báo cáo ", "  ", null, null, null, TaskSource.WEB);
    }

    @ParameterizedTest(name = "{0} → {1}: {2}")
    @CsvSource({
        "TODO, IN_PROGRESS, true", "TODO, DONE, true", "TODO, CANCELLED, true",
        "IN_PROGRESS, TODO, true", "IN_PROGRESS, DONE, true", "IN_PROGRESS, CANCELLED, true",
        "DONE, TODO, true", "DONE, IN_PROGRESS, true", "DONE, CANCELLED, false",
        "CANCELLED, TODO, true", "CANCELLED, IN_PROGRESS, false", "CANCELLED, DONE, false"
    })
    void shouldFollowTransitionTable(TaskStatus from, TaskStatus to, boolean allowed) {
        assertThat(from.canTransitionTo(to)).isEqualTo(allowed);
    }

    @Test
    void shouldNormalizeInputOnCreate() {
        Task task = newTask();

        assertThat(task.getTitle()).isEqualTo("Viết báo cáo");
        assertThat(task.getDescription()).isNull();
        assertThat(task.getPriority()).isEqualTo(TaskPriority.MEDIUM);
        assertThat(task.getStatus()).isEqualTo(TODO);
    }

    @Test
    void shouldTrackStartAndCompletionTimes() {
        Task task = newTask();

        task.changeStatus(IN_PROGRESS, T1);
        task.changeStatus(DONE, T2);
        assertThat(task.getStartedAt()).isEqualTo(T1);
        assertThat(task.getCompletedAt()).isEqualTo(T2);

        // Mở lại: xóa thời điểm hoàn thành, giữ thời điểm bắt đầu lần đầu
        task.changeStatus(IN_PROGRESS, T2);
        assertThat(task.getCompletedAt()).isNull();
        assertThat(task.getStartedAt()).isEqualTo(T1);
    }

    @Test
    void shouldIgnoreSameStatusAndRejectInvalidTransition() {
        Task task = newTask();
        task.changeStatus(TODO, T1);
        task.changeStatus(CANCELLED, T1);

        assertThatThrownBy(() -> task.changeStatus(DONE, T2))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("INVALID_STATUS_TRANSITION");
    }

    @Test
    void shouldBeOverdueOnlyWhenOpenAndPastDue() {
        Task task = Task.create(UUID.randomUUID(), "A", null, TaskPriority.HIGH, T1, 30, TaskSource.WEB);

        assertThat(task.isOverdue(T1)).isFalse();
        assertThat(task.isOverdue(T2)).isTrue();
        task.changeStatus(DONE, T2);
        assertThat(task.isOverdue(T2)).isFalse();
        assertThat(newTask().isOverdue(T2)).isFalse();
    }
}
