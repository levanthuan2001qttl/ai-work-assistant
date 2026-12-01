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
    void everyCodeShouldHaveTitleInBothLanguages() throws Exception {
        for (String bundle : new String[] {"messages.properties", "messages_en.properties"}) {
            java.util.Properties messages = new java.util.Properties();
            try (var reader = new java.io.InputStreamReader(
                    getClass().getClassLoader().getResourceAsStream(bundle), java.nio.charset.StandardCharsets.UTF_8)) {
                messages.load(reader);
            }
            for (ErrorCode code : ErrorCode.values()) {
                assertThat(messages.getProperty(code.titleKey()))
                        .as("%s in %s", code.titleKey(), bundle)
                        .isNotBlank();
            }
        }
    }

    @Test
    void fieldValidationExceptionShouldBeValidationError() {
        FieldValidationException ex = new FieldValidationException("remindAt", "validation.reminder.past");

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
        assertThat(ex.getField()).isEqualTo("remindAt");
        assertThat(ex.getMessageKey()).isEqualTo("validation.reminder.past");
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
