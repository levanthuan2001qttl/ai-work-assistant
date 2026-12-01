package com.aiworkassistant.support;

import com.aiworkassistant.notification.api.NotificationMessage;
import com.aiworkassistant.notification.channel.NotificationChannelSender;
import com.aiworkassistant.notification.domain.NotificationChannel;
import com.aiworkassistant.notification.domain.NotificationChannelType;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/** Kênh EMAIL giả trong integration test: ghi lại tin đã gửi, có thể giả lập lỗi. */
public class FakeNotificationSender implements NotificationChannelSender {

    public record Sent(String target, NotificationMessage message) {}

    private final List<Sent> sent = new CopyOnWriteArrayList<>();
    private final AtomicInteger failuresLeft = new AtomicInteger();

    @Override
    public NotificationChannelType type() {
        return NotificationChannelType.EMAIL;
    }

    @Override
    public String send(NotificationChannel channel, NotificationMessage message) {
        if (failuresLeft.getAndUpdate(n -> Math.max(0, n - 1)) > 0) {
            throw new IllegalStateException("Mail server unavailable");
        }
        sent.add(new Sent(channel.getTarget(), message));
        return "fake-" + sent.size();
    }

    /** {@code count} lần gửi kế tiếp sẽ lỗi. */
    public void failNext(int count) {
        failuresLeft.set(count);
    }

    public List<Sent> sentTo(String target) {
        return sent.stream().filter(s -> s.target().equals(target)).toList();
    }

    public void reset() {
        failuresLeft.set(0);
    }
}
