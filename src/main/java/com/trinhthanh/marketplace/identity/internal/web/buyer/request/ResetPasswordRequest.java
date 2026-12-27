package com.trinhthanh.marketplace.identity.internal.web.buyer.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Set a new password with the token of a Reset link. The new password follows the rules of register. */
public record ResetPasswordRequest(
        @NotBlank @Size(max = 200) String token,
        @NotBlank @Size(min = 8, max = 128) String newPassword) {}
