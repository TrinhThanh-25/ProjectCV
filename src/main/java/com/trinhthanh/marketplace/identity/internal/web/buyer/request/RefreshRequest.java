package com.trinhthanh.marketplace.identity.internal.web.buyer.request;

import org.jspecify.annotations.Nullable;

/** The body of a refresh by a mobile client. A browser sends no body: its token is in the cookie. */
public record RefreshRequest(@Nullable String refreshToken) {}
