package com.aiworkassistant.task.service;

import com.aiworkassistant.task.api.TaskLookup;
import com.aiworkassistant.task.domain.Task;
import com.aiworkassistant.task.repository.TaskRepository;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TaskLookupService implements TaskLookup {

    private final TaskRepository tasks;

    @Override
    public Optional<TaskRef> findForUser(UUID userId, UUID taskId) {
        return tasks.findByIdAndUserIdAndDeletedAtIsNull(taskId, userId).map(TaskLookupService::toRef);
    }

    @Override
    public Optional<TaskRef> findById(UUID taskId) {
        return tasks.findById(taskId)
                .filter(task -> task.getDeletedAt() == null)
                .map(TaskLookupService::toRef);
    }

    private static TaskRef toRef(Task task) {
        return new TaskRef(
                task.getId(),
                task.getUserId(),
                task.getTitle(),
                task.getDueAt(),
                task.getPriority().name(),
                task.getStatus().name(),
                task.getStatus().isOpen());
    }
}
