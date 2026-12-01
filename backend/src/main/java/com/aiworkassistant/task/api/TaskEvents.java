package com.aiworkassistant.task.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Sự kiện của module task, phát trong cùng transaction với thay đổi (module reminder lắng nghe để tạo, tính lại,
 * hủy lời nhắc). Listener ném lỗi thì cả thay đổi bị hủy.
 */
public final class TaskEvents {

    private TaskEvents() {}

    /**
     * Task mới.
     *
     * @param reminders lời nhắc gửi kèm; null = dùng lời nhắc mặc định theo cài đặt người dùng (FR-REM-02)
     */
    public record TaskCreated(UUID taskId, UUID userId, Instant dueAt, List<ReminderInput> reminders) {}

    /** Hạn của task thay đổi ({@code dueAt} null = bỏ hạn). */
    public record TaskDueChanged(UUID taskId, UUID userId, Instant dueAt) {}

    /** Task không còn mở: hoàn thành, hủy hoặc bị xóa. */
    public record TaskClosed(UUID taskId, UUID userId) {}
}
