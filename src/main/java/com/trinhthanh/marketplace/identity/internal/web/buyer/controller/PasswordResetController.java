package com.trinhthanh.marketplace.identity.internal.web.buyer.controller;

import com.trinhthanh.marketplace.identity.internal.service.reset.PasswordResetService;
import com.trinhthanh.marketplace.identity.internal.web.buyer.request.PasswordResetRequest;
import com.trinhthanh.marketplace.identity.internal.web.buyer.request.ResetPasswordRequest;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Password reset for a signed-out User: ask for a Reset link by email, then set a new password with it. */
@RestController
@RequestMapping("/api/v1/auth/password-reset")
class PasswordResetController {

    private final PasswordResetService resets;

    PasswordResetController(PasswordResetService resets) {
        this.resets = resets;
    }

    /** Always 202 with no body, so it does not tell whether the email is registered. */
    @PostMapping("/request")
    @ApiResponse(responseCode = "202", description = "Accepted. A Reset link is emailed if the address is registered")
    ResponseEntity<Void> request(
            @Valid @RequestBody PasswordResetRequest request,
            HttpServletRequest http,
            @Nullable IdempotentRequest key) {
        resets.request(request.email(), http.getRemoteAddr(), key);
        return ResponseEntity.accepted().build();
    }

    /** Sets the password, signs every Session out and issues no tokens: the User signs in themself. */
    @PostMapping
    @ApiResponse(responseCode = "204", description = "The password was set and every session was signed out")
    ResponseEntity<Void> reset(
            @Valid @RequestBody ResetPasswordRequest request,
            HttpServletRequest http,
            @Nullable IdempotentRequest key) {
        resets.reset(request.token(), request.newPassword(), http.getRemoteAddr(), key);
        return ResponseEntity.noContent().build();
    }
}
