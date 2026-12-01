package com.aiworkassistant.common.exception;

/** Tài nguyên không tồn tại hoặc không thuộc về người dùng hiện tại (luôn trả 404, không để lộ). */
public class NotFoundException extends BusinessException {

    public NotFoundException() {
        super(ErrorCode.NOT_FOUND);
    }
}
