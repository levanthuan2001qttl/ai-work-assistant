package com.aiworkassistant.notification.service;

import com.aiworkassistant.notification.api.NotificationMessage;
import com.aiworkassistant.notification.api.Notifier;
import com.aiworkassistant.notification.channel.NotificationChannelSender;
import com.aiworkassistant.notification.domain.NotificationChannel;
import com.aiworkassistant.notification.domain.NotificationChannelType;
import com.aiworkassistant.notification.domain.NotificationLog;
import com.aiworkassistant.notification.repository.NotificationChannelRepository;
import com.aiworkassistant.notification.repository.NotificationLogRepository;
import java.time.Clock;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * Gửi thông báo qua mọi kênh đang bật của người dùng và ghi nhật ký từng lần gửi. Không chạy trong transaction:
 * lời gọi ra ngoài (Telegram…) không được giữ kết nối DB (docs/CodingStandards.md §2.3).
 */
@Slf4j
@Service
public class NotificationService implements Notifier {

    private final NotificationChannelRepository channels;
    private final NotificationLogRepository logs;
    private final Map<NotificationChannelType, NotificationChannelSender> senders;
    private final Clock clock;

    public NotificationService(
            NotificationChannelRepository channels,
            NotificationLogRepository logs,
            ObjectProvider<NotificationChannelSender> senders,
            Clock clock) {
        this.channels = channels;
        this.logs = logs;
        this.clock = clock;
        this.senders = new EnumMap<>(NotificationChannelType.class);
        // Chưa có bộ gửi nào (trước khi có Telegram) thì danh sách rỗng: mọi lời nhắc báo NO_CHANNEL.
        senders.orderedStream().forEach(sender -> {
            if (this.senders.putIfAbsent(sender.type(), sender) != null) {
                throw new IllegalStateException("Duplicate notification sender for " + sender.type());
            }
        });
    }

    @Override
    public Result deliver(UUID userId, NotificationMessage message) {
        List<NotificationChannel> usable = channels.findByUserIdAndEnabledTrue(userId).stream()
                .filter(channel -> senders.containsKey(channel.getType()))
                .toList();
        if (usable.isEmpty()) {
            return Result.noChannel();
        }

        String lastError = null;
        boolean delivered = false;
        for (NotificationChannel channel : usable) {
            try {
                String providerId = senders.get(channel.getType()).send(channel, message);
                logs.save(NotificationLog.sent(
                        userId,
                        channel.getType(),
                        message.eventType(),
                        message.referenceId(),
                        providerId,
                        clock.instant()));
                delivered = true;
            } catch (Exception ex) {
                lastError = channel.getType() + ": " + ex.getMessage();
                log.warn("Sending {} via {} failed for user {}", message.eventType(), channel.getType(), userId, ex);
                logs.save(NotificationLog.failed(
                        userId,
                        channel.getType(),
                        message.eventType(),
                        message.referenceId(),
                        lastError,
                        clock.instant()));
            }
        }
        return delivered ? Result.delivered() : Result.failed(lastError);
    }
}
