package com.trinhthanh.marketplace.platform;

/** A signed access token and how long it lives, in seconds. */
public record IssuedAccessToken(String value, long expiresInSeconds) {}
