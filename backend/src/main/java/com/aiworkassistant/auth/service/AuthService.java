package com.aiworkassistant.auth.service;

import com.aiworkassistant.auth.dto.LoginRequest;
import com.aiworkassistant.auth.dto.RegisterRequest;
import com.aiworkassistant.common.exception.BusinessException;
import com.aiworkassistant.common.exception.ErrorCode;
import com.aiworkassistant.common.web.ClientInfo;
import com.aiworkassistant.user.api.NewUserAccount;
import com.aiworkassistant.user.api.UserAccounts;
import com.aiworkassistant.user.api.UserResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Đăng ký, đăng nhập, làm mới token, đăng xuất (FR-AUTH-01 → 03, 06). */
@Service
@RequiredArgsConstructor
public class AuthService {

    /** Kết quả cấp phiên: access token + refresh token mới. */
    public record AuthResult(String accessToken, long expiresIn, UserResponse user, IssuedRefreshToken refreshToken) {}

    private final UserAccounts userAccounts;
    private final RefreshTokenService refreshTokens;
    private final AccessTokenService accessTokens;
    private final AuthRateLimiter rateLimiter;

    @Transactional
    public AuthResult register(RegisterRequest request, ClientInfo client) {
        rateLimiter.acquireRegistration(client.ipAddress());
        UserResponse user = userAccounts.register(new NewUserAccount(
                request.email(), request.password(), request.fullName(), request.timezone(), request.locale()));
        return startSession(user, client);
    }

    public AuthResult login(LoginRequest request, ClientInfo client) {
        String email = UserAccounts.normalizeEmail(request.email());
        rateLimiter.checkLogin(client.ipAddress(), email);
        UserResponse user;
        try {
            user = userAccounts.authenticate(email, request.password());
        } catch (BusinessException ex) {
            if (ex.getErrorCode() == ErrorCode.INVALID_CREDENTIALS) {
                rateLimiter.recordFailedLogin(client.ipAddress(), email);
            }
            throw ex;
        }
        rateLimiter.resetLogin(client.ipAddress(), email);
        return startSession(user, client);
    }

    public AuthResult refresh(String rawRefreshToken, ClientInfo client) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        IssuedRefreshToken next = refreshTokens.rotate(rawRefreshToken, client);
        UserResponse user = userAccounts.findActiveById(next.userId()).orElseThrow(() -> {
            // Tài khoản bị khóa: kết thúc phiên luôn
            refreshTokens.endSession(next.sessionId());
            return new BusinessException(ErrorCode.UNAUTHORIZED);
        });
        return new AuthResult(accessTokens.issue(user, next.sessionId()), accessTokens.ttlSeconds(), user, next);
    }

    public void logout(String rawRefreshToken) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            refreshTokens.endSession(rawRefreshToken);
        }
    }

    private AuthResult startSession(UserResponse user, ClientInfo client) {
        IssuedRefreshToken refreshToken = refreshTokens.startSession(user.id(), client);
        return new AuthResult(
                accessTokens.issue(user, refreshToken.sessionId()), accessTokens.ttlSeconds(), user, refreshToken);
    }
}
