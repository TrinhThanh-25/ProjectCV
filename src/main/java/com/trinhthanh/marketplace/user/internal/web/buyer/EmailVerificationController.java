package com.trinhthanh.marketplace.user.internal.web.buyer;

import com.trinhthanh.marketplace.shared.security.CurrentUser;
import com.trinhthanh.marketplace.user.internal.service.verification.EmailVerificationService;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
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
    private final CurrentUser currentUser;

    EmailVerificationController(EmailVerificationService verification, CurrentUser currentUser) {
        this.verification = verification;
        this.currentUser = currentUser;
    }

    @PostMapping
    @ApiResponse(responseCode = "204", description = "Verified, or already verified")
    ResponseEntity<Void> verify(@Valid @RequestBody VerifyEmailRequest request) {
        verification.verify(currentUser.id(), request.code());
        return ResponseEntity.noContent().build();
    }
}
