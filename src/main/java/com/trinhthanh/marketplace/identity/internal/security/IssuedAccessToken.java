package com.trinhthanh.marketplace.identity.internal.security;

/** A signed access token and how long it lives, in seconds. */
public record IssuedAccessToken(String value, long expiresInSeconds) {}
