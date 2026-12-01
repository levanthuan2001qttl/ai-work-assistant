package com.aiworkassistant.common.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class ErrorCodeTest {

    @Test
    void shouldBuildKebabCaseTypeAndMessageKey() {
        assertThat(ErrorCode.EMAIL_ALREADY_EXISTS.typePath()).isEqualTo("/problems/email-already-exists");
        assertThat(ErrorCode.EMAIL_ALREADY_EXISTS.titleKey()).isEqualTo("error.email-already-exists.title");
        assertThat(ErrorCode.EMAIL_ALREADY_EXISTS.status()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void businessExceptionShouldKeepCodeAndCopyArgs() {
        Object[] args = {1, "x"};
        BusinessException ex = new BusinessException(ErrorCode.NOT_FOUND, "some.key", args);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        assertThat(ex.getDetailKey()).isEqualTo("some.key");
        assertThat(ex.getArgs()).containsExactly(1, "x").isNotSameAs(args);
        assertThat(ex.getMessage()).isEqualTo("NOT_FOUND (some.key)");
        assertThat(new NotFoundException().getMessage()).isEqualTo("NOT_FOUND");
    }
}
