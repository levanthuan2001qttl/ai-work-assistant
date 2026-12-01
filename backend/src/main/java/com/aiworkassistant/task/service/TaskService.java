package com.aiworkassistant.task.service;

import com.aiworkassistant.common.exception.BusinessException;
import com.aiworkassistant.common.exception.ErrorCode;
import com.aiworkassistant.common.exception.NotFoundException;
import com.aiworkassistant.common.web.PageResponse;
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
import java.util.UUID;
import lombok.RequiredArgsConstructor;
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
        return mapper.toResponse(tasks.saveAndFlush(task), clock.instant());
    }

    @Transactional
    public TaskResponse update(UUID userId, UUID taskId, UpdateTaskRequest request) {
        Task task = load(userId, taskId);
        if (task.getVersion() != request.version()) {
            throw new BusinessException(ErrorCode.VERSION_CONFLICT);
        }
        task.update(
                request.title(),
                request.description(),
                request.priority(),
                toInstant(request.dueAt()),
                request.estimatedMinutes());
        return mapper.toResponse(tasks.saveAndFlush(task), clock.instant());
    }

    @Transactional
    public TaskResponse changeStatus(UUID userId, UUID taskId, TaskStatus status) {
        Task task = load(userId, taskId);
        Instant now = clock.instant();
        task.changeStatus(status, now);
        return mapper.toResponse(tasks.saveAndFlush(task), now);
    }

    @Transactional
    public void delete(UUID userId, UUID taskId) {
        load(userId, taskId).softDelete(clock.instant());
    }

    private Task load(UUID userId, UUID taskId) {
        return tasks.findByIdAndUserIdAndDeletedAtIsNull(taskId, userId).orElseThrow(NotFoundException::new);
    }

    private static Instant toInstant(OffsetDateTime value) {
        return value == null ? null : value.toInstant();
    }
}
