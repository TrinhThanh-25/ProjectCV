package com.trinhthanh.marketplace.identity.internal.service.session;

/** What a sign-in or a refresh hands back: the access token, its lifetime in seconds, and the new refresh token. */
public record IssuedTokens(String accessToken, long expiresIn, String refreshToken) {}
