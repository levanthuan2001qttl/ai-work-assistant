package com.aiworkassistant.task.controller;

import com.aiworkassistant.common.security.AuthUser;
import com.aiworkassistant.common.web.PageResponse;
import com.aiworkassistant.task.dto.ChangeTaskStatusRequest;
import com.aiworkassistant.task.dto.CreateTaskRequest;
import com.aiworkassistant.task.dto.TaskListQuery;
import com.aiworkassistant.task.dto.TaskResponse;
import com.aiworkassistant.task.dto.TaskSummaryResponse;
import com.aiworkassistant.task.dto.UpdateTaskRequest;
import com.aiworkassistant.task.service.TaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Quản lý task (docs/API.md §3.3). Task của người khác luôn trả 404. */
@Tag(name = "Tasks")
@RestController
@RequestMapping("/api/v1/tasks")
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;

    @Operation(summary = "Danh sách task: lọc, tìm, sắp xếp, phân trang")
    @GetMapping
    public PageResponse<TaskSummaryResponse> list(
            AuthUser user, @Valid @ParameterObject @ModelAttribute TaskListQuery query) {
        return taskService.list(user.id(), query);
    }

    @Operation(summary = "Tạo task")
    @PostMapping
    public ResponseEntity<TaskResponse> create(AuthUser user, @Valid @RequestBody CreateTaskRequest request) {
        TaskResponse created = taskService.create(user.id(), request);
        return ResponseEntity.created(URI.create("/api/v1/tasks/" + created.id()))
                .body(created);
    }

    @Operation(summary = "Chi tiết task")
    @GetMapping("/{id}")
    public TaskResponse get(AuthUser user, @PathVariable UUID id) {
        return taskService.get(user.id(), id);
    }

    @Operation(summary = "Cập nhật task (gửi kèm version để phát hiện sửa đồng thời)")
    @PutMapping("/{id}")
    public TaskResponse update(AuthUser user, @PathVariable UUID id, @Valid @RequestBody UpdateTaskRequest request) {
        return taskService.update(user.id(), id, request);
    }

    @Operation(summary = "Đổi trạng thái task")
    @PatchMapping("/{id}/status")
    public TaskResponse changeStatus(
            AuthUser user, @PathVariable UUID id, @Valid @RequestBody ChangeTaskStatusRequest request) {
        return taskService.changeStatus(user.id(), id, request.status());
    }

    @Operation(summary = "Xóa task (xóa mềm)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(AuthUser user, @PathVariable UUID id) {
        taskService.delete(user.id(), id);
    }
}
