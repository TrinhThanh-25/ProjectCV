package com.trinhthanh.marketplace.identity.internal.web.buyer.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** The Verification code a User typed. Whitespace around it is dropped, as a pasted code often carries some. */
public record VerifyEmailRequest(
        @NotNull @Pattern(regexp = "\\d{6}") String code) {

    public VerifyEmailRequest {
        code = code == null ? null : code.strip();
    }
}
