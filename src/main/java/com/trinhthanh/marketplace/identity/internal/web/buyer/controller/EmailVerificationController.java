package com.trinhthanh.marketplace.identity.internal.web.buyer.controller;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.identity.internal.service.verification.EmailVerificationService;
import com.trinhthanh.marketplace.identity.internal.web.buyer.request.VerifyEmailRequest;
import com.trinhthanh.marketplace.identity.internal.web.buyer.response.CodeRequestedResponse;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Email verification: the signed-in User types the code they were emailed. */
@RestController
@RequestMapping("/api/v1/me/email-verification")
class EmailVerificationController {

    private final EmailVerificationService verification;
    private final CurrentUserApi currentUser;

    EmailVerificationController(EmailVerificationService verification, CurrentUserApi currentUser) {
        this.verification = verification;
        this.currentUser = currentUser;
    }

    @PostMapping
    @ApiResponse(responseCode = "204", description = "Verified, or already verified")
    ResponseEntity<Void> verify(@Valid @RequestBody VerifyEmailRequest request, @Nullable IdempotentRequest key) {
        verification.verify(currentUser.id(), request.code(), key);
        return ResponseEntity.noContent().build();
    }

    /** Sends a new code. Only the newest code works. */
    @PostMapping("/code")
    @ApiResponse(responseCode = "202", description = "A new code was sent; it expires at expiresAt")
    ResponseEntity<CodeRequestedResponse> requestCode(HttpServletRequest http, @Nullable IdempotentRequest key) {
        var expiresAt = verification.requestCode(currentUser.id(), http.getRemoteAddr(), key);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(new CodeRequestedResponse(expiresAt));
    }
}
