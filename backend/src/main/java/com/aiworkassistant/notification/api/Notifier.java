package com.aiworkassistant.notification.api;

import java.util.UUID;

/** Gửi thông báo tới mọi kênh đang bật của người dùng. */
public interface Notifier {

    enum Outcome {
        /** Đã gửi thành công qua ít nhất một kênh. */
        DELIVERED,
        /** Người dùng chưa có kênh nào đang bật (hoặc chưa hỗ trợ kênh đó): không cần thử lại. */
        NO_CHANNEL,
        /** Mọi kênh đều lỗi: có thể thử lại sau. */
        FAILED
    }

    record Result(Outcome outcome, String error) {

        public static final String NO_CHANNEL_ERROR = "NO_CHANNEL";

        public static Result delivered() {
            return new Result(Outcome.DELIVERED, null);
        }

        public static Result noChannel() {
            return new Result(Outcome.NO_CHANNEL, NO_CHANNEL_ERROR);
        }

        public static Result failed(String error) {
            return new Result(Outcome.FAILED, error);
        }
    }

    Result deliver(UUID userId, NotificationMessage message);
}
