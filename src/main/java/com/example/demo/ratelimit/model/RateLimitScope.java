package com.example.demo.ratelimit.model;

public enum RateLimitScope {
    GLOBAL,
    IP,
    USER,
    ENDPOINT_GLOBAL,
    ENDPOINT_IP,
    ENDPOINT_USER;

    public boolean isAllowedAt(RateLimitStage stage) {
        return switch (this) {
            case GLOBAL, IP -> stage == RateLimitStage.PRE_AUTH;
            case USER, ENDPOINT_GLOBAL, ENDPOINT_USER -> stage == RateLimitStage.POST_AUTH;
            case ENDPOINT_IP -> true;
        };
    }

    public boolean isEndpoint() {
        return this == ENDPOINT_GLOBAL || this == ENDPOINT_IP || this == ENDPOINT_USER;
    }
}
