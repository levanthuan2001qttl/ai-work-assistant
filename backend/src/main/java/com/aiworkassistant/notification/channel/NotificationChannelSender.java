package com.aiworkassistant.notification.channel;

import com.aiworkassistant.notification.api.NotificationMessage;
import com.aiworkassistant.notification.domain.NotificationChannel;
import com.aiworkassistant.notification.domain.NotificationChannelType;

/**
 * Bộ gửi cho một loại kênh. Thêm kênh mới (Telegram ở bước 5, Email ở Phase 2, Teams…) chỉ cần thêm một bean
 * cài đặt interface này; module reminder không phải sửa.
 */
public interface NotificationChannelSender {

    NotificationChannelType type();

    /**
     * Gửi thông báo.
     *
     * @return id tin nhắn phía nhà cung cấp (có thể null), lưu vào notification_logs
     * @throws Exception khi gửi lỗi; lỗi được ghi log và lời nhắc sẽ được thử lại
     */
    String send(NotificationChannel channel, NotificationMessage message) throws Exception;
}
