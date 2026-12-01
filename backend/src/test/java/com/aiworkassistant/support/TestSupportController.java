package com.aiworkassistant.support;

import com.aiworkassistant.common.exception.BusinessException;
import com.aiworkassistant.common.exception.ErrorCode;
import com.aiworkassistant.common.exception.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Controller chỉ có trong test, dùng để kiểm tra xử lý lỗi và bảo mật dùng chung. */
@RestController
@RequestMapping("/api/v1/test-support")
class TestSupportController {

    record SampleRequest(
            @NotBlank String title, @Size(max = 5) String code) {}

    @GetMapping("/me")
    Map<String, String> me(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("userId", jwt.getSubject());
    }

    @PostMapping("/validate")
    SampleRequest validate(@Valid @RequestBody SampleRequest request) {
        return request;
    }

    @GetMapping("/business")
    void business() {
        throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS, "error.validation-error.detail", 3);
    }

    @GetMapping("/not-found")
    void notFound() {
        throw new NotFoundException();
    }

    @GetMapping("/conflict")
    void conflict() {
        throw new ObjectOptimisticLockingFailureException("Task", "id");
    }

    @GetMapping("/boom")
    void boom() {
        throw new IllegalStateException("unexpected");
    }

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    Map<String, String> adminOnly() {
        return Map.of("ok", "true");
    }
}
