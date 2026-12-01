package com.aiworkassistant.common.exception;

/**
 * Exception nghiệp vụ. {@link GlobalExceptionHandler} chuyển thành ProblemDetail (RFC 9457).
 *
 * <p>{@code detailKey} là key trong messages*.properties (có thể null). {@code args} dùng để điền tham số
 * vào thông báo.
 */
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;
    private final String detailKey;
    private final transient Object[] args;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, null);
    }

    public BusinessException(ErrorCode errorCode, String detailKey, Object... args) {
        super(errorCode.name() + (detailKey != null ? " (" + detailKey + ")" : ""));
        this.errorCode = errorCode;
        this.detailKey = detailKey;
        this.args = args;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public String getDetailKey() {
        return detailKey;
    }

    public Object[] getArgs() {
        return args.clone();
    }
}
