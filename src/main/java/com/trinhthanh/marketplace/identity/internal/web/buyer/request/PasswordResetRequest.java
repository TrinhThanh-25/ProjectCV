package com.trinhthanh.marketplace.identity.internal.web.buyer.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;

/** Ask for a Reset link. The email is trimmed and lower-cased as at register, so it matches the stored one. */
public record PasswordResetRequest(
        @NotBlank @Email @Size(max = 254) String email) {

    public PasswordResetRequest {
        email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }
}
