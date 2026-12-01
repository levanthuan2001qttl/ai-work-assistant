package com.aiworkassistant.support;

import java.time.Duration;
import java.time.Instant;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

/** Tạo access token cho test. */
public final class TestTokens {

    public static final String ISSUER = "ai-work-assistant";

    private TestTokens() {}

    public static String token(JwtEncoder encoder, String subject, String role) {
        return token(encoder, ISSUER, subject, role, Instant.now(), Duration.ofMinutes(15));
    }

    public static String token(
            JwtEncoder encoder, String issuer, String subject, String role, Instant issuedAt, Duration ttl) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(subject)
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(ttl))
                .claim("role", role)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
