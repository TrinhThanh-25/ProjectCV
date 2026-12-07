package com.trinhthanh.marketplace.identity.internal.service.auth;

/**
 * The auth rate limits (security.md#abuse-protection). Each one names an entry of
 * {@code marketplace.rate-limit.limits}, which holds its size and period.
 */
public enum AuthRateLimit {
    REGISTER_IP("register-ip"),
    LOGIN_IP("login-ip"),
    LOGIN_ACCOUNT("login-account"),
    REFRESH_IP("refresh-ip"),
    REFRESH_SESSION("refresh-session"),
    GOOGLE_IP("google-ip"),
    VERIFICATION_SEND_IP("verification-send-ip"),
    VERIFICATION_SEND_USER_MINUTE("verification-send-user-minute"),
    VERIFICATION_SEND_USER_HOUR("verification-send-user-hour"),
    PASSWORD_RESET_IP("password-reset-ip"),
    PASSWORD_RESET_ACCOUNT("password-reset-account"),
    PASSWORD_RESET_SUBMIT_IP("password-reset-submit-ip");

    private final String configName;

    AuthRateLimit(String configName) {
        this.configName = configName;
    }

    /** The key under {@code marketplace.rate-limit.limits}. */
    public String configName() {
        return configName;
    }
}
