package com.aiworkassistant.common.exception;

import com.aiworkassistant.common.web.TraceIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Chuyển mọi lỗi thành ProblemDetail theo RFC 9457, kèm {@code code} (mã lỗi ổn định) và {@code traceId}. Lỗi
 * xác thực/phân quyền từ Spring Security cũng được chuyển tới đây (xem SecurityConfig).
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Map<Integer, ErrorCode> CODE_BY_STATUS = Map.of(
            400, ErrorCode.VALIDATION_ERROR,
            401, ErrorCode.UNAUTHORIZED,
            403, ErrorCode.FORBIDDEN,
            404, ErrorCode.NOT_FOUND,
            429, ErrorCode.RATE_LIMITED,
            500, ErrorCode.INTERNAL_ERROR);

    private final MessageSource messages;

    public GlobalExceptionHandler(MessageSource messages) {
        this.messages = messages;
    }

    @ExceptionHandler(FieldValidationException.class)
    ResponseEntity<ProblemDetail> handleFieldValidation(FieldValidationException ex, HttpServletRequest request) {
        ProblemDetail problem = problem(
                ErrorCode.VALIDATION_ERROR, message("error.validation-error.detail", 1), request.getRequestURI());
        problem.setProperty("errors", List.of(Map.of("field", ex.getField(), "message", message(ex.getMessageKey()))));
        return ResponseEntity.badRequest()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    @ExceptionHandler(BusinessException.class)
    ResponseEntity<ProblemDetail> handleBusiness(BusinessException ex, HttpServletRequest request) {
        String detail = ex.getDetailKey() == null ? null : message(ex.getDetailKey(), ex.getArgs());
        return respond(ex.getErrorCode(), detail, request);
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ProblemDetail> handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
        ErrorCode code = isExpiredToken(ex) ? ErrorCode.TOKEN_EXPIRED : ErrorCode.UNAUTHORIZED;
        ResponseEntity<ProblemDetail> response = respond(code, null, request);
        return ResponseEntity.status(response.getStatusCode())
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(response.getBody());
    }

    @ExceptionHandler(RateLimitedException.class)
    ResponseEntity<ProblemDetail> handleRateLimited(RateLimitedException ex, HttpServletRequest request) {
        ResponseEntity<ProblemDetail> response = respond(ex.getErrorCode(), null, request);
        return ResponseEntity.status(response.getStatusCode())
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()))
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(response.getBody());
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        return respond(ErrorCode.FORBIDDEN, null, request);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ResponseEntity<ProblemDetail> handleOptimisticLock(
            ObjectOptimisticLockingFailureException ex, HttpServletRequest request) {
        return respond(ErrorCode.VERSION_CONFLICT, null, request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), ex);
        return respond(ErrorCode.INTERNAL_ERROR, null, request);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Locale locale = LocaleContextHolder.getLocale();
        List<Map<String, String>> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> fieldError(error, locale))
                .toList();
        String detail = message("error.validation-error.detail", errors.size());
        ProblemDetail problem = problem(ErrorCode.VALIDATION_ERROR, detail, requestUri(request));
        problem.setProperty("errors", errors);
        return ResponseEntity.badRequest()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    /** Bổ sung {@code code}, {@code traceId}, tiêu đề đã dịch cho các lỗi chuẩn của Spring MVC (404, 405, 415...). */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        // Một số handler của lớp cha (404, 405...) truyền body = null; tạo ProblemDetail trước để bổ sung trường.
        Object resolvedBody = body;
        if (resolvedBody == null && ex instanceof ErrorResponse errorResponse) {
            resolvedBody = errorResponse.updateAndGetBody(getMessageSource(), LocaleContextHolder.getLocale());
        }
        if (resolvedBody instanceof ProblemDetail problem) {
            ErrorCode code = CODE_BY_STATUS.get(statusCode.value());
            if (code != null) {
                problem.setTitle(message(code.titleKey()));
                problem.setType(URI.create(code.typePath()));
                problem.setProperty("code", code.name());
            } else {
                HttpStatus resolved = HttpStatus.resolve(statusCode.value());
                problem.setProperty("code", resolved != null ? resolved.name() : "HTTP_" + statusCode.value());
            }
            if (problem.getInstance() == null) {
                problem.setInstance(URI.create(requestUri(request)));
            }
            problem.setProperty("traceId", MDC.get(TraceIdFilter.MDC_KEY));
        }
        return super.handleExceptionInternal(ex, resolvedBody, headers, statusCode, request);
    }

    private ResponseEntity<ProblemDetail> respond(ErrorCode code, String detail, HttpServletRequest request) {
        return ResponseEntity.status(code.status())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem(code, detail, request.getRequestURI()));
    }

    private ProblemDetail problem(ErrorCode code, String detail, String instance) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(code.status(), detail);
        problem.setTitle(message(code.titleKey()));
        problem.setType(URI.create(code.typePath()));
        problem.setInstance(URI.create(instance));
        problem.setProperty("code", code.name());
        problem.setProperty("traceId", MDC.get(TraceIdFilter.MDC_KEY));
        return problem;
    }

    private Map<String, String> fieldError(FieldError error, Locale locale) {
        return Map.of("field", error.getField(), "message", messages.getMessage(error, locale));
    }

    private String message(String key, Object... args) {
        return messages.getMessage(key, args, key, LocaleContextHolder.getLocale());
    }

    private static boolean isExpiredToken(AuthenticationException ex) {
        return ex instanceof InvalidBearerTokenException
                && ex.getMessage() != null
                && ex.getMessage().toLowerCase(Locale.ROOT).contains("expired");
    }

    private static String requestUri(WebRequest request) {
        return request instanceof ServletWebRequest servlet
                ? servlet.getRequest().getRequestURI()
                : request.getDescription(false).replaceFirst("^uri=", "");
    }
}
