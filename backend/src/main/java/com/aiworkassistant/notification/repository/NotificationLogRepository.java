package com.aiworkassistant.notification.repository;

import com.aiworkassistant.notification.domain.NotificationLog;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, UUID> {

    List<NotificationLog> findByReferenceIdOrderByCreatedAtAsc(UUID referenceId);
}
