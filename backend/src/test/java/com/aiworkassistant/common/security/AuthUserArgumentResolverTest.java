package com.aiworkassistant.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.Jwt;

class AuthUserArgumentResolverTest {

    private static Jwt jwt(String subject, String sid) {
        Jwt.Builder builder = Jwt.withTokenValue("t")
                .header("alg", "HS256")
                .subject(subject)
                .claim("role", "USER")
                .issuedAt(Instant.now());
        if (sid != null) {
            builder.claim("sid", sid);
        }
        return builder.build();
    }

    @Test
    void shouldReadUserIdSessionAndRole() {
        UUID id = UUID.randomUUID();
        UUID sid = UUID.randomUUID();

        AuthUser user = AuthUserArgumentResolver.fromJwt(jwt(id.toString(), sid.toString()));

        assertThat(user).isEqualTo(new AuthUser(id, sid, "USER"));
    }

    @Test
    void shouldAllowMissingSessionId() {
        UUID id = UUID.randomUUID();

        assertThat(AuthUserArgumentResolver.fromJwt(jwt(id.toString(), null)).sessionId())
                .isNull();
    }

    @Test
    void shouldRejectMalformedSubject() {
        assertThatThrownBy(() -> AuthUserArgumentResolver.fromJwt(jwt("not-a-uuid", null)))
                .isInstanceOf(BadCredentialsException.class);
    }
}
