package com.aiworkassistant.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aiworkassistant.notification.api.NotificationMessage;
import com.aiworkassistant.notification.api.Notifier;
import com.aiworkassistant.notification.channel.NotificationChannelSender;
import com.aiworkassistant.notification.domain.NotificationChannel;
import com.aiworkassistant.notification.domain.NotificationChannelType;
import com.aiworkassistant.notification.domain.NotificationLog;
import com.aiworkassistant.notification.repository.NotificationChannelRepository;
import com.aiworkassistant.notification.repository.NotificationLogRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;

class NotificationServiceTest {

    static final Instant NOW = Instant.parse("2026-12-03T03:00:00Z");
    static final UUID USER = UUID.randomUUID();
    static final NotificationMessage MESSAGE = new NotificationMessage.TaskReminder(
            UUID.randomUUID(), UUID.randomUUID(), "Việc", NOW, "HIGH", ZoneId.of("Asia/Ho_Chi_Minh"), "vi");

    final NotificationChannelRepository channels = mock(NotificationChannelRepository.class);
    final NotificationLogRepository logs = mock(NotificationLogRepository.class);
    final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    @SuppressWarnings("unchecked")
    private NotificationService service(NotificationChannelSender... senders) {
        ObjectProvider<NotificationChannelSender> provider = mock(ObjectProvider.class);
        when(provider.orderedStream()).thenAnswer(invocation -> Stream.of(senders));
        return new NotificationService(channels, logs, provider, clock);
    }

    private static NotificationChannelSender sender(NotificationChannelType type, String result, boolean fail) {
        return new NotificationChannelSender() {
            @Override
            public NotificationChannelType type() {
                return type;
            }

            @Override
            public String send(NotificationChannel channel, NotificationMessage message) {
                if (fail) {
                    throw new IllegalStateException("x".repeat(600));
                }
                return result;
            }
        };
    }

    private static NotificationChannel channel(NotificationChannelType type) {
        return NotificationChannel.link(USER, type, type + "-target", null, NOW);
    }

    @Test
    void shouldReportNoChannelWhenNoneLinkedOrNoSenderForIt() {
        when(channels.findByUserIdAndEnabledTrue(USER)).thenReturn(List.of());
        assertThat(service().deliver(USER, MESSAGE)).isEqualTo(Notifier.Result.noChannel());

        // Có kênh TELEGRAM nhưng chưa có bộ gửi Telegram
        when(channels.findByUserIdAndEnabledTrue(USER)).thenReturn(List.of(channel(NotificationChannelType.TELEGRAM)));
        Notifier.Result result =
                service(sender(NotificationChannelType.EMAIL, "1", false)).deliver(USER, MESSAGE);
        assertThat(result.outcome()).isEqualTo(Notifier.Outcome.NO_CHANNEL);
        assertThat(result.error()).isEqualTo(Notifier.Result.NO_CHANNEL_ERROR);
    }

    @Test
    void shouldDeliverWhenAtLeastOneChannelSucceedsAndLogEachAttempt() {
        when(channels.findByUserIdAndEnabledTrue(USER))
                .thenReturn(List.of(channel(NotificationChannelType.TELEGRAM), channel(NotificationChannelType.EMAIL)));
        NotificationService service = service(
                sender(NotificationChannelType.TELEGRAM, null, true),
                sender(NotificationChannelType.EMAIL, "mail-1", false));

        assertThat(service.deliver(USER, MESSAGE)).isEqualTo(Notifier.Result.delivered());

        ArgumentCaptor<NotificationLog> saved = ArgumentCaptor.forClass(NotificationLog.class);
        verify(logs, times(2)).save(saved.capture());
        assertThat(saved.getAllValues())
                .extracting(NotificationLog::getStatus)
                .containsExactly(NotificationLog.Status.FAILED, NotificationLog.Status.SENT);
        NotificationLog failed = saved.getAllValues().getFirst();
        assertThat(failed.getErrorMessage()).startsWith("TELEGRAM: xxx").hasSize(500);
        assertThat(failed.getEventType()).isEqualTo("TASK_REMINDER");
        assertThat(failed.getReferenceId()).isEqualTo(MESSAGE.referenceId());
        assertThat(failed.getCreatedAt()).isEqualTo(NOW);
        assertThat(saved.getAllValues().get(1).getProviderMessageId()).isEqualTo("mail-1");
    }

    @Test
    void shouldFailWhenAllChannelsFail() {
        when(channels.findByUserIdAndEnabledTrue(USER)).thenReturn(List.of(channel(NotificationChannelType.EMAIL)));

        Notifier.Result result =
                service(sender(NotificationChannelType.EMAIL, null, true)).deliver(USER, MESSAGE);

        assertThat(result.outcome()).isEqualTo(Notifier.Outcome.FAILED);
        assertThat(result.error()).startsWith("EMAIL: ");
        verify(logs).save(any(NotificationLog.class));
    }

    @Test
    void shouldRejectTwoSendersForSameChannel() {
        assertThatThrownBy(() -> service(
                        sender(NotificationChannelType.EMAIL, "a", false),
                        sender(NotificationChannelType.EMAIL, "b", false)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("EMAIL");
    }

    @Test
    void channelCanBeDisabled() {
        NotificationChannel channel = channel(NotificationChannelType.EMAIL);
        channel.setEnabled(false);
        assertThat(channel.isEnabled()).isFalse();
    }
}
