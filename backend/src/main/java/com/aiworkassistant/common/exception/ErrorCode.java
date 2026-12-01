package com.aiworkassistant.common.exception;

import java.util.Locale;
import org.springframework.http.HttpStatus;

/**
 * Mã lỗi ổn định trả về cho client trong trường {@code code} của ProblemDetail.
 * Danh sách đầy đủ: docs/API.md §1.
 */
public enum ErrorCode {
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST),
    INCORRECT_PASSWORD(HttpStatus.BAD_REQUEST),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED),
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED),
    FORBIDDEN(HttpStatus.FORBIDDEN),
    ACCOUNT_LOCKED(HttpStatus.FORBIDDEN),
    NOT_FOUND(HttpStatus.NOT_FOUND),
    EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT),
    VERSION_CONFLICT(HttpStatus.CONFLICT),
    INVALID_STATUS_TRANSITION(HttpStatus.CONFLICT),
    REMINDER_LIMIT_EXCEEDED(HttpStatus.CONFLICT),
    REMINDER_NOT_PENDING(HttpStatus.CONFLICT),
    TASK_CLOSED(HttpStatus.CONFLICT),
    TELEGRAM_ALREADY_LINKED(HttpStatus.CONFLICT),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR);

    private final HttpStatus status;

    ErrorCode(HttpStatus status) {
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }

    /** Key trong messages*.properties cho tiêu đề lỗi, ví dụ {@code error.not-found.title}. */
    public String titleKey() {
        return "error." + slug() + ".title";
    }

    /** Đường dẫn dùng làm {@code type} của ProblemDetail, ví dụ {@code /problems/not-found}. */
    public String typePath() {
        return "/problems/" + slug();
    }

    private String slug() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
