package com.aiworkassistant.task.service;

import com.aiworkassistant.common.exception.BusinessException;
import com.aiworkassistant.common.exception.ErrorCode;
import com.aiworkassistant.common.exception.NotFoundException;
import com.aiworkassistant.common.web.PageResponse;
import com.aiworkassistant.task.api.TaskEvents;
import com.aiworkassistant.task.domain.Task;
import com.aiworkassistant.task.domain.TaskSource;
import com.aiworkassistant.task.domain.TaskStatus;
import com.aiworkassistant.task.dto.CreateTaskRequest;
import com.aiworkassistant.task.dto.TaskListQuery;
import com.aiworkassistant.task.dto.TaskResponse;
import com.aiworkassistant.task.dto.TaskSummaryResponse;
import com.aiworkassistant.task.dto.UpdateTaskRequest;
import com.aiworkassistant.task.mapper.TaskMapper;
import com.aiworkassistant.task.repository.TaskRepository;
import com.aiworkassistant.task.repository.TaskSearchRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Nghiệp vụ task (FR-TASK-01 → 06). Mọi thao tác đều giới hạn trong task của người dùng hiện tại. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TaskService {

    private final TaskRepository tasks;
    private final TaskSearchRepository search;
    private final TaskMapper mapper;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public PageResponse<TaskSummaryResponse> list(UUID userId, TaskListQuery query) {
        Instant now = clock.instant();
        return PageResponse.of(search.search(userId, query, now), task -> mapper.toSummary(task, now));
    }

    public TaskResponse get(UUID userId, UUID taskId) {
        return mapper.toResponse(load(userId, taskId), clock.instant());
    }

    @Transactional
    public TaskResponse create(UUID userId, CreateTaskRequest request) {
        Task task = Task.create(
                userId,
                request.title(),
                request.description(),
                request.priority(),
                toInstant(request.dueAt()),
                request.estimatedMinutes(),
                TaskSource.WEB);
        tasks.saveAndFlush(task);
        events.publishEvent(new TaskEvents.TaskCreated(task.getId(), userId, task.getDueAt(), request.reminders()));
        return mapper.toResponse(task, clock.instant());
    }

    @Transactional
    public TaskResponse update(UUID userId, UUID taskId, UpdateTaskRequest request) {
        Task task = load(userId, taskId);
        if (task.getVersion() != request.version()) {
            throw new BusinessException(ErrorCode.VERSION_CONFLICT);
        }
        Instant previousDue = task.getDueAt();
        task.update(
                request.title(),
                request.description(),
                request.priority(),
                toInstant(request.dueAt()),
                request.estimatedMinutes());
        tasks.saveAndFlush(task);
        if (!Objects.equals(previousDue, task.getDueAt())) {
            events.publishEvent(new TaskEvents.TaskDueChanged(task.getId(), userId, task.getDueAt()));
        }
        return mapper.toResponse(task, clock.instant());
    }

    @Transactional
    public TaskResponse changeStatus(UUID userId, UUID taskId, TaskStatus status) {
        Task task = load(userId, taskId);
        Instant now = clock.instant();
        boolean wasOpen = task.getStatus().isOpen();
        task.changeStatus(status, now);
        tasks.saveAndFlush(task);
        if (wasOpen && !task.getStatus().isOpen()) {
            events.publishEvent(new TaskEvents.TaskClosed(task.getId(), userId));
        }
        return mapper.toResponse(task, now);
    }

    @Transactional
    public void delete(UUID userId, UUID taskId) {
        Task task = load(userId, taskId);
        task.softDelete(clock.instant());
        events.publishEvent(new TaskEvents.TaskClosed(task.getId(), userId));
    }

    private Task load(UUID userId, UUID taskId) {
        return tasks.findByIdAndUserIdAndDeletedAtIsNull(taskId, userId).orElseThrow(NotFoundException::new);
    }

    private static Instant toInstant(OffsetDateTime value) {
        return value == null ? null : value.toInstant();
    }
}
