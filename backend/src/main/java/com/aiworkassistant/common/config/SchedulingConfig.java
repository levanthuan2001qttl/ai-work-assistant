package com.aiworkassistant.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Bật {@code @Scheduled} (job gửi lời nhắc...). Với virtual threads, Spring Boot chạy job trên virtual thread. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class SchedulingConfig {}
