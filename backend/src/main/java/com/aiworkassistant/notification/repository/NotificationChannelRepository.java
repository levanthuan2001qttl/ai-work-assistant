package com.aiworkassistant.notification.repository;

import com.aiworkassistant.notification.domain.NotificationChannel;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationChannelRepository extends JpaRepository<NotificationChannel, UUID> {

    List<NotificationChannel> findByUserIdAndEnabledTrue(UUID userId);
}
