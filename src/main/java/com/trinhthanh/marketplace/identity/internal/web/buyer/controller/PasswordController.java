package com.trinhthanh.marketplace.identity.internal.web.buyer.controller;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.identity.internal.service.auth.PasswordService;
import com.trinhthanh.marketplace.identity.internal.web.buyer.request.ChangePasswordRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Change password. Every other Session is signed out; this one keeps working, with no new tokens. */
@RestController
@RequestMapping("/api/v1/me/password")
class PasswordController {

    private final PasswordService passwords;
    private final CurrentUserApi currentUser;

    PasswordController(PasswordService passwords, CurrentUserApi currentUser) {
        this.passwords = passwords;
        this.currentUser = currentUser;
    }

    @PostMapping
    ResponseEntity<Void> change(@Valid @RequestBody ChangePasswordRequest request) {
        passwords.change(currentUser.id(), currentUser.sessionId(), request.currentPassword(), request.newPassword());
        return ResponseEntity.noContent().build();
    }
}
