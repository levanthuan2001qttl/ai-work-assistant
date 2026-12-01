package com.aiworkassistant.task.api;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Tra cứu thông tin task cho module khác (reminder, telegram). Task đã xóa coi như không tồn tại. */
public interface TaskLookup {

    record TaskRef(UUID id, UUID userId, String title, Instant dueAt, String priority, String status, boolean open) {}

    /** Task thuộc về người dùng (để kiểm tra quyền). */
    Optional<TaskRef> findForUser(UUID userId, UUID taskId);

    /** Task theo id, không kiểm tra người dùng (dùng cho job nền). */
    Optional<TaskRef> findById(UUID taskId);
}
