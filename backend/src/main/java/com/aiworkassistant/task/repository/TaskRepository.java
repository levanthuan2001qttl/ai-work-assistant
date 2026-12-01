package com.aiworkassistant.task.repository;

import com.aiworkassistant.task.domain.Task;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<Task, UUID> {

    /** Task chưa xóa và thuộc về người dùng; trả rỗng nếu không thỏa (controller trả 404, không để lộ). */
    Optional<Task> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);
}
