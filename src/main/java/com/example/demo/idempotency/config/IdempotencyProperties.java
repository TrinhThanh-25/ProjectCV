package com.example.demo.idempotency.config;

import java.util.Base64;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.idempotency.fingerprint")
public record IdempotencyProperties(String activeKeyId, Map<String, String> keys) {
    public IdempotencyProperties {
        if (activeKeyId == null || keys == null || !keys.containsKey(activeKeyId)) {
            throw new IllegalArgumentException("Idempotency fingerprint verification keyring is required");
        }
        keys = Map.copyOf(keys);
        try {
            for (Map.Entry<String, String> entry : keys.entrySet()) {
                if (!entry.getKey().matches("[A-Za-z0-9._-]{1,64}")
                    || Base64.getDecoder().decode(entry.getValue()).length < 32) {
                    throw new IllegalArgumentException();
                }
            }
        } catch (IllegalArgumentException exception) {
            // Never expose a bound key or decoder exception containing key material.
            throw new IllegalArgumentException("Invalid idempotency fingerprint verification keyring");
        }
    }

    @Override
    public String toString() { return "IdempotencyProperties[redacted]"; }
}
