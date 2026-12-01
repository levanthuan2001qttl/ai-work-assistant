package com.aiworkassistant.common.security;

import java.util.UUID;
import org.springframework.core.MethodParameter;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** Cho phép controller nhận tham số {@link AuthUser} thay vì tự đọc JWT. userId không bao giờ lấy từ client. */
public class AuthUserArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return AuthUser.class.equals(parameter.getParameterType());
    }

    @Override
    public AuthUser resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest,
            WebDataBinderFactory binderFactory) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            throw new AuthenticationCredentialsNotFoundException("No JWT authentication");
        }
        return fromJwt(jwtAuthentication.getToken());
    }

    static AuthUser fromJwt(Jwt jwt) {
        try {
            String sid = jwt.getClaimAsString("sid");
            return new AuthUser(
                    UUID.fromString(jwt.getSubject()),
                    sid != null ? UUID.fromString(sid) : null,
                    jwt.getClaimAsString("role"));
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new BadCredentialsException("Malformed token claims", ex);
        }
    }
}
