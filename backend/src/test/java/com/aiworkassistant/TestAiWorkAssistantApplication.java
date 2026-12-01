package com.aiworkassistant;

import org.springframework.boot.SpringApplication;

/** Chạy ứng dụng local với PostgreSQL từ Testcontainers (không cần docker compose). */
public class TestAiWorkAssistantApplication {

    public static void main(String[] args) {
        SpringApplication.from(AiWorkAssistantApplication::main)
                .with(TestcontainersConfiguration.class)
                .run(args);
    }
}
