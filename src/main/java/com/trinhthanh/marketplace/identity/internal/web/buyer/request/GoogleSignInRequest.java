package com.trinhthanh.marketplace.identity.internal.web.buyer.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The ID token the client got from Google Identity Services or the native Google SDK. */
public record GoogleSignInRequest(
        @NotBlank @Size(max = 8192) String idToken) {}
