package com.aiworkassistant.common.config;

import com.aiworkassistant.common.security.AuthUserArgumentResolver;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    public static final Locale VIETNAMESE = Locale.of("vi");

    /** Ngôn ngữ thông báo lỗi theo header {@code Accept-Language}: vi (mặc định) hoặc en. */
    @Bean(name = "localeResolver")
    LocaleResolver localeResolver() {
        AcceptHeaderLocaleResolver resolver = new AcceptHeaderLocaleResolver();
        resolver.setSupportedLocales(List.of(VIETNAMESE, Locale.ENGLISH));
        resolver.setDefaultLocale(VIETNAMESE);
        return resolver;
    }

    /** Inject {@link Clock} thay vì gọi {@code Instant.now()} trực tiếp, để test được. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /** Controller nhận tham số {@code AuthUser} (người dùng hiện tại). */
    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new AuthUserArgumentResolver());
    }
}
