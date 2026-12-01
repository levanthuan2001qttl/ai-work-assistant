package com.aiworkassistant.common.config;

import com.aiworkassistant.common.security.AuthUser;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.List;
import java.util.Map;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearerAuth";

    static {
        // AuthUser được điền từ access token, không phải tham số client gửi lên
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(AuthUser.class);
    }

    @Bean
    OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("AI Work Assistant API")
                        .version("v1")
                        .description("Xem docs/API.md cho quy ước chung và bảng mã lỗi."))
                .components(new Components()
                        .addSecuritySchemes(
                                BEARER,
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }

    /**
     * Mọi trường của schema {@code *Response} đều luôn có trong JSON, trừ trường được đánh dấu
     * {@code @Schema(nullable = true)}. Nhờ vậy type TypeScript sinh ra (openapi-typescript) không bị optional
     * thừa.
     */
    @Bean
    OpenApiCustomizer requiredResponseProperties() {
        return openApi -> {
            if (openApi.getComponents() == null || openApi.getComponents().getSchemas() == null) {
                return;
            }
            openApi.getComponents().getSchemas().forEach((name, schema) -> {
                if (!name.endsWith("Response") || schema.getProperties() == null) {
                    return;
                }
                Map<String, Schema> properties = schema.getProperties();
                List<String> required = properties.entrySet().stream()
                        .filter(entry -> !isNullable(entry.getValue()))
                        .map(Map.Entry::getKey)
                        .toList();
                schema.setRequired(required);
            });
        };
    }

    private static boolean isNullable(Schema<?> property) {
        return Boolean.TRUE.equals(property.getNullable())
                || (property.getTypes() != null && property.getTypes().contains("null"));
    }
}
