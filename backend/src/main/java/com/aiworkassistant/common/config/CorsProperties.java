package com.aiworkassistant.common.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Danh sách domain frontend được phép gọi API (biến môi trường {@code APP_CORS_ALLOWED_ORIGINS}). */
@ConfigurationProperties("app.cors")
public record CorsProperties(List<String> allowedOrigins) {

    public CorsProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
    }
}
