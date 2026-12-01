package com.aiworkassistant.common.exception;

/**
 * Lỗi dữ liệu của một trường chỉ phát hiện được ở tầng nghiệp vụ (ví dụ thời điểm nhắc đã qua). Trả về
 * {@code 400 VALIDATION_ERROR} với {@code errors: [{field, message}]} giống lỗi Bean Validation.
 */
public class FieldValidationException extends BusinessException {

    private final String field;
    private final String messageKey;

    public FieldValidationException(String field, String messageKey) {
        super(ErrorCode.VALIDATION_ERROR, null);
        this.field = field;
        this.messageKey = messageKey;
    }

    public String getField() {
        return field;
    }

    public String getMessageKey() {
        return messageKey;
    }
}
