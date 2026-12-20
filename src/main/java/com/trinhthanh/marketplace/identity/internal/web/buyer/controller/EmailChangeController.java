package com.trinhthanh.marketplace.identity.internal.web.buyer.controller;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.identity.internal.service.MeQueryService;
import com.trinhthanh.marketplace.identity.internal.service.verification.EmailChangeService;
import com.trinhthanh.marketplace.identity.internal.web.buyer.request.StartEmailChangeRequest;
import com.trinhthanh.marketplace.identity.internal.web.buyer.request.VerifyEmailRequest;
import com.trinhthanh.marketplace.identity.internal.web.buyer.response.MeResponse;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.shared.idempotency.Idempotent;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Email change: start it with the current password, then prove the code emailed to the new address. */
@RestController
@RequestMapping("/api/v1/me/email-change")
class EmailChangeController {

    private final EmailChangeService emailChange;
    private final MeQueryService queries;
    private final CurrentUserApi currentUser;

    EmailChangeController(EmailChangeService emailChange, MeQueryService queries, CurrentUserApi currentUser) {
        this.emailChange = emailChange;
        this.queries = queries;
        this.currentUser = currentUser;
    }

    @PostMapping
    @ApiResponse(responseCode = "202", description = "A code was sent to the new address")
    ResponseEntity<Void> start(
            @Valid @RequestBody StartEmailChangeRequest request,
            HttpServletRequest http,
            @Nullable IdempotentRequest key) {
        emailChange.start(currentUser.id(), request.newEmail(), request.currentPassword(), http.getRemoteAddr(), key);
        return ResponseEntity.accepted().build();
    }

    @Idempotent(refusals = true)
    @PostMapping("/verify")
    @ApiResponse(responseCode = "200", description = "The email switched; the caller's User")
    MeResponse verify(@Valid @RequestBody VerifyEmailRequest request) {
        emailChange.prove(currentUser.id(), request.code());
        return MeResponse.from(queries.viewOf(currentUser.id()));
    }
}
