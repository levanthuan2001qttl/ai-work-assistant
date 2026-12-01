package com.aiworkassistant.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

/** Kênh nhận thông báo đã liên kết của người dùng, ví dụ một chat Telegram. */
@Entity
@Table(name = "notification_channels")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NotificationChannel {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private NotificationChannelType type;

    /** Telegram chat_id hoặc địa chỉ email. */
    @Column(nullable = false, length = 255)
    private String target;

    @Column(name = "display_name", length = 100)
    private String displayName;

    @Column(nullable = false)
    private boolean enabled;

    @Column(name = "verified_at", nullable = false)
    private Instant verifiedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static NotificationChannel link(
            UUID userId, NotificationChannelType type, String target, String displayName, Instant verifiedAt) {
        NotificationChannel channel = new NotificationChannel();
        channel.userId = userId;
        channel.type = type;
        channel.target = target;
        channel.displayName = displayName;
        channel.enabled = true;
        channel.verifiedAt = verifiedAt;
        return channel;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}
