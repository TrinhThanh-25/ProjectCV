package com.trinhthanh.marketplace.identity.internal.web.buyer.controller;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.identity.internal.service.SellerRegistrationService;
import com.trinhthanh.marketplace.identity.internal.web.buyer.response.TokenResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Registers the caller as a Seller and returns new tokens for their Session that carry {@code SELLER}. */
@RestController
@RequestMapping("/api/v1/me/seller-registration")
class SellerRegistrationController {

    private final SellerRegistrationService registration;
    private final CurrentUserApi currentUser;

    SellerRegistrationController(SellerRegistrationService registration, CurrentUserApi currentUser) {
        this.registration = registration;
        this.currentUser = currentUser;
    }

    @ApiResponse(responseCode = "200", description = "New tokens that carry SELLER")
    @ApiResponse(
            responseCode = "401",
            description = "AUTHENTICATION_REQUIRED, IDENTITY_REFRESH_TOKEN_INVALID",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "IDENTITY_EMAIL_NOT_VERIFIED", content = @Content)
    @PostMapping
    ResponseEntity<TokenResponse> register(
            @RequestHeader(value = RefreshCookies.CLIENT_TYPE_HEADER, required = false) @Nullable String clientType) {
        return RefreshCookies.deliver(
                HttpStatus.OK,
                registration.register(currentUser.id(), currentUser.sessionId()),
                RefreshCookies.isMobile(clientType));
    }
}
