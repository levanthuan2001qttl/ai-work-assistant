package com.aiworkassistant.task.mapper;

import com.aiworkassistant.task.domain.Task;
import com.aiworkassistant.task.dto.TaskResponse;
import com.aiworkassistant.task.dto.TaskSummaryResponse;
import java.time.Instant;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface TaskMapper {

    @Mapping(target = "overdue", expression = "java(task.isOverdue(now))")
    TaskResponse toResponse(Task task, @Context Instant now);

    @Mapping(target = "overdue", expression = "java(task.isOverdue(now))")
    TaskSummaryResponse toSummary(Task task, @Context Instant now);
}
