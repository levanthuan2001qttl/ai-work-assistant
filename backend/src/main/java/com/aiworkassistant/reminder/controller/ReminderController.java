package com.aiworkassistant.reminder.controller;

import com.aiworkassistant.common.security.AuthUser;
import com.aiworkassistant.reminder.dto.ReminderResponse;
import com.aiworkassistant.reminder.service.ReminderService;
import com.aiworkassistant.task.api.ReminderInput;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Lời nhắc của task (docs/API.md §3.4). Task của người khác trả 404. */
@Tag(name = "Reminders")
@RestController
@RequestMapping("/api/v1/tasks/{taskId}/reminders")
@RequiredArgsConstructor
public class ReminderController {

    private final ReminderService reminderService;

    @Operation(summary = "Danh sách lời nhắc của task (mọi trạng thái), theo thời điểm nhắc")
    @GetMapping
    public List<ReminderResponse> list(AuthUser user, @PathVariable UUID taskId) {
        return reminderService.list(user.id(), taskId);
    }

    @Operation(summary = "Thêm lời nhắc (tối đa 5 lời nhắc đang chờ mỗi task)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReminderResponse add(AuthUser user, @PathVariable UUID taskId, @Valid @RequestBody ReminderInput request) {
        return reminderService.add(user.id(), taskId, request);
    }

    @Operation(summary = "Xóa lời nhắc đang chờ gửi")
    @DeleteMapping("/{reminderId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(AuthUser user, @PathVariable UUID taskId, @PathVariable UUID reminderId) {
        reminderService.delete(user.id(), taskId, reminderId);
    }
}
