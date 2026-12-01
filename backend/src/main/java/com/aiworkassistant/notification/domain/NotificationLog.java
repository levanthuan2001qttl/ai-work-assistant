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
import org.hibernate.annotations.UuidGenerator;

/** Nhật ký mỗi lần gửi thông báo qua một kênh (bảng notification_logs). */
@Entity
@Table(name = "notification_logs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NotificationLog {

    public enum Status {
        SENT,
        FAILED
    }

    private static final int MAX_ERROR_LENGTH = 500;

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationChannelType channel;

    @Column(name = "event_type", nullable = false, length = 50)
    private String eventType;

    @Column(name = "reference_id")
    private UUID referenceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    @Column(name = "provider_message_id", length = 100)
    private String providerMessageId;

    @Column(name = "error_message", length = MAX_ERROR_LENGTH)
    private String errorMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public static NotificationLog sent(
            UUID userId,
            NotificationChannelType channel,
            String eventType,
            UUID referenceId,
            String providerMessageId,
            Instant at) {
        NotificationLog log = base(userId, channel, eventType, referenceId, at);
        log.status = Status.SENT;
        log.providerMessageId = providerMessageId;
        return log;
    }

    public static NotificationLog failed(
            UUID userId,
            NotificationChannelType channel,
            String eventType,
            UUID referenceId,
            String error,
            Instant at) {
        NotificationLog log = base(userId, channel, eventType, referenceId, at);
        log.status = Status.FAILED;
        log.errorMessage = truncate(error);
        return log;
    }

    private static NotificationLog base(
            UUID userId, NotificationChannelType channel, String eventType, UUID referenceId, Instant at) {
        NotificationLog log = new NotificationLog();
        log.userId = userId;
        log.channel = channel;
        log.eventType = eventType;
        log.referenceId = referenceId;
        log.createdAt = at;
        return log;
    }

    static String truncate(String value) {
        if (value == null) return null;
        return value.length() <= MAX_ERROR_LENGTH ? value : value.substring(0, MAX_ERROR_LENGTH);
    }
}
