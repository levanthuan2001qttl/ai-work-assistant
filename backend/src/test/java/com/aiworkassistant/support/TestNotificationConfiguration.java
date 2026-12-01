package com.aiworkassistant.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/** Thêm kênh gửi giả {@link FakeNotificationSender} (Telegram thật có ở bước 5). */
@TestConfiguration(proxyBeanMethods = false)
public class TestNotificationConfiguration {

    @Bean
    FakeNotificationSender fakeNotificationSender() {
        return new FakeNotificationSender();
    }
}
