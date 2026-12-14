package com.trinhthanh.marketplace.identity.internal.web.admin.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Suspend a User. The reason is trimmed as it comes in, so its length is checked in the form that is stored. */
public record SuspendRequest(@NotBlank @Size(max = 500) String reason) {

    public SuspendRequest {
        reason = reason == null ? null : reason.strip();
    }
}
