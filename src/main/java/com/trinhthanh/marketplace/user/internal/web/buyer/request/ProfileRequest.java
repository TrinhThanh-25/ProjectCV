package com.trinhthanh.marketplace.user.internal.web.buyer.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Change the display name. It is trimmed as it comes in, and has the registration's rule: 1 to 100 characters. */
public record ProfileRequest(@NotBlank @Size(max = 100) String displayName) {

    public ProfileRequest {
        displayName = displayName == null ? null : displayName.strip();
    }
}
