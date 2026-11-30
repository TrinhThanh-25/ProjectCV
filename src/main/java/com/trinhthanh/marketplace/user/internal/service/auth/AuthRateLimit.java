package com.trinhthanh.marketplace.user.internal.service.auth;

/**
 * The auth rate limits (security.md#abuse-protection). Each one names an entry of
 * {@code marketplace.rate-limit.limits}, which holds its size and period.
 */
public enum AuthRateLimit {
    REGISTER_IP("register-ip"),
    LOGIN_IP("login-ip"),
    LOGIN_ACCOUNT("login-account"),
    REFRESH_IP("refresh-ip"),
    REFRESH_SESSION("refresh-session");

    private final String configName;

    AuthRateLimit(String configName) {
        this.configName = configName;
    }

    /** The key under {@code marketplace.rate-limit.limits}. */
    public String configName() {
        return configName;
    }
}
