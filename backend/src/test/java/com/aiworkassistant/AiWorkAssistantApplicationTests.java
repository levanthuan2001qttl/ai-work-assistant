package com.aiworkassistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aiworkassistant.support.IntegrationTest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
class AiWorkAssistantApplicationTests {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void shouldApplyAllPhaseOneMigrations() {
        List<String> tables = jdbc.queryForList(
                "select table_name from information_schema.tables where table_schema = 'public'", String.class);

        assertThat(tables)
                .contains(
                        "users",
                        "user_settings",
                        "refresh_tokens",
                        "tasks",
                        "reminders",
                        "notification_channels",
                        "telegram_link_codes",
                        "notification_logs");
    }

    @Test
    void shouldGenerateUuidV7AndEnforceCaseInsensitiveUniqueEmail() {
        jdbc.update("insert into users (email, password_hash, full_name) values ('Dup@Example.com', 'x', 'A')");

        String version = jdbc.queryForObject(
                "select uuid_extract_version(id)::text from users where email = 'Dup@Example.com'", String.class);
        assertThat(version).isEqualTo("7");

        Integer duplicates = jdbc.queryForObject("""
                select count(*) from (
                    select 1 from users where lower(email) = lower('dup@example.com')
                ) t
                """, Integer.class);
        assertThat(duplicates).isEqualTo(1);

        assertThatThrownBy(() -> jdbc.update(
                        "insert into users (email, password_hash, full_name) values ('dup@example.com', 'x', 'B')"))
                .hasMessageContaining("uk_users_email");

        jdbc.update("delete from users where lower(email) = 'dup@example.com'");
    }
}
