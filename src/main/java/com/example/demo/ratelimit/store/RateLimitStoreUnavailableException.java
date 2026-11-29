package com.example.demo.ratelimit.store;

public class RateLimitStoreUnavailableException extends RuntimeException {

    public RateLimitStoreUnavailableException(Throwable cause) {
        super("Rate-limit store unavailable", cause);
    }
}
