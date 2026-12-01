package com.aiworkassistant.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Cookie chứa refresh token cho web (docs/Architecture.md §5.3). */
@ConfigurationProperties("app.security.refresh-cookie")
public record RefreshCookieProperties(
        @DefaultValue("refresh_token") String name,
        @DefaultValue("/api/v1/auth") String path,
        @DefaultValue("true") boolean secure,
        @DefaultValue("Strict") String sameSite) {}
