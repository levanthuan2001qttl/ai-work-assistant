package com.aiworkassistant.auth.service;

import com.aiworkassistant.auth.domain.RefreshToken;
import com.aiworkassistant.auth.repository.RefreshTokenRepository;
import com.aiworkassistant.common.exception.BusinessException;
import com.aiworkassistant.common.exception.ErrorCode;
import com.aiworkassistant.common.security.JwtProperties;
import com.aiworkassistant.common.web.ClientInfo;
import com.aiworkassistant.user.api.PasswordChangedEvent;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Quản lý refresh token (docs/Architecture.md §6): token ngẫu nhiên 256 bit, chỉ lưu SHA-256, xoay vòng mỗi lần
 * dùng. Token cũ bị dùng lại (dấu hiệu bị đánh cắp) → thu hồi cả phiên.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    /**
     * Khoảng chồng lấn sau khi xoay vòng (rotation overlap): token cũ vẫn đổi được token mới trong cùng phiên.
     * Cần cho các trường hợp hợp lệ như hai tab refresh cùng lúc, hoặc tải lại trang khi response refresh chưa về
     * (trình duyệt bỏ Set-Cookie). Sau khoảng này, dùng lại token cũ bị coi là đánh cắp.
     */
    static final Duration ROTATION_GRACE = Duration.ofSeconds(30);

    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository tokens;
    private final JwtProperties jwtProperties;
    private final Clock clock;

    /** Bắt đầu phiên đăng nhập mới. */
    @Transactional
    public IssuedRefreshToken startSession(UUID userId, ClientInfo client) {
        String rawToken = newRawToken();
        RefreshToken token = persist(userId, UUID.randomUUID(), rawToken, client, clock.instant());
        return toIssued(rawToken, token);
    }

    /** Đổi refresh token cũ lấy token mới trong cùng phiên. */
    @Transactional(noRollbackFor = BusinessException.class)
    public IssuedRefreshToken rotate(String rawToken, ClientInfo client) {
        Instant now = clock.instant();
        RefreshToken current =
                tokens.findByTokenHashForUpdate(hash(rawToken)).orElseThrow(RefreshTokenService::invalid);

        if (current.isRevoked()) {
            boolean recentlyRotated = current.wasRotatedAfter(now.minus(ROTATION_GRACE));
            if (recentlyRotated && tokens.countByFamilyIdAndRevokedAtIsNull(current.getFamilyId()) > 0) {
                // Trong khoảng chồng lấn và phiên vẫn còn hiệu lực: cấp thêm token mới cho cùng phiên
                String nextRawToken = newRawToken();
                return toIssued(
                        nextRawToken, persist(current.getUserId(), current.getFamilyId(), nextRawToken, client, now));
            }
            if (!recentlyRotated) {
                int revoked = tokens.revokeFamily(current.getFamilyId(), now);
                log.warn(
                        "Refresh token reuse detected for user {} session {}; revoked {} token(s)",
                        current.getUserId(),
                        current.getFamilyId(),
                        revoked);
            }
            throw invalid();
        }
        if (current.isExpired(now)) {
            throw invalid();
        }

        String nextRawToken = newRawToken();
        RefreshToken next = persist(current.getUserId(), current.getFamilyId(), nextRawToken, client, now);
        current.replaceWith(next.getId(), now);
        return toIssued(nextRawToken, next);
    }

    /** Đăng xuất: thu hồi cả phiên chứa token này. Token không tồn tại thì bỏ qua. */
    @Transactional
    public void endSession(String rawToken) {
        tokens.findByTokenHash(hash(rawToken)).ifPresent(token -> endSession(token.getFamilyId()));
    }

    @Transactional
    public void endSession(UUID sessionId) {
        tokens.revokeFamily(sessionId, clock.instant());
    }

    /** Đổi mật khẩu → thu hồi mọi phiên khác của người dùng, giữ lại phiên hiện tại. */
    @EventListener
    public void onPasswordChanged(PasswordChangedEvent event) {
        Instant now = clock.instant();
        int revoked = event.keepSessionId() == null
                ? tokens.revokeAllForUser(event.userId(), now)
                : tokens.revokeOtherFamilies(event.userId(), event.keepSessionId(), now);
        log.info(
                "Password changed for user {}; revoked {} refresh token(s) of other sessions", event.userId(), revoked);
    }

    private RefreshToken persist(UUID userId, UUID sessionId, String rawToken, ClientInfo client, Instant now) {
        Instant expiresAt = now.plus(jwtProperties.refreshTokenTtl());
        return tokens.save(RefreshToken.issue(
                userId, sessionId, hash(rawToken), expiresAt, client.userAgent(), client.ipAddress()));
    }

    private static IssuedRefreshToken toIssued(String rawToken, RefreshToken token) {
        return new IssuedRefreshToken(rawToken, token.getUserId(), token.getFamilyId(), token.getExpiresAt());
    }

    private static String newRawToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 not available", ex);
        }
    }

    private static BusinessException invalid() {
        return new BusinessException(ErrorCode.UNAUTHORIZED);
    }
}
