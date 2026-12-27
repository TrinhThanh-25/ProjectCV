package com.trinhthanh.marketplace.identity.internal.web.buyer.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;

/** Start an Email change. The address is trimmed and lower-cased as it comes in, like at register. */
public record StartEmailChangeRequest(
        @NotBlank @Email @Size(max = 254) String newEmail,
        @NotBlank @Size(max = 128) String currentPassword) {

    public StartEmailChangeRequest {
        newEmail = newEmail == null ? null : newEmail.strip().toLowerCase(Locale.ROOT);
    }
}
