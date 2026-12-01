package com.aiworkassistant.task.repository;

import com.aiworkassistant.task.domain.Task;
import com.aiworkassistant.task.domain.TaskStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TaskRepository extends JpaRepository<Task, UUID> {

    /** Task chưa xóa và thuộc về người dùng; trả rỗng nếu không thỏa (controller trả 404, không để lộ). */
    Optional<Task> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);

    @Query("""
            select t from Task t
            where t.userId = :userId and t.deletedAt is null and t.status in :statuses
              and t.dueAt < :end
            order by t.dueAt asc, t.id desc
            """)
    List<Task> findDueBefore(
            @Param("userId") UUID userId,
            @Param("statuses") Collection<TaskStatus> statuses,
            @Param("end") Instant end,
            Limit limit);

    @Query("""
            select t from Task t
            where t.userId = :userId and t.deletedAt is null and t.status in :statuses
              and t.dueAt >= :from and t.dueAt < :to
            order by t.dueAt asc, t.id desc
            """)
    List<Task> findDueBetween(
            @Param("userId") UUID userId,
            @Param("statuses") Collection<TaskStatus> statuses,
            @Param("from") Instant from,
            @Param("to") Instant to,
            Limit limit);
}
