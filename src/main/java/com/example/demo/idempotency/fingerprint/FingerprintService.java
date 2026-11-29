package com.example.demo.idempotency.fingerprint;

import com.example.demo.idempotency.config.IdempotencyProperties;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;

@Service
public class FingerprintService {
    private final CanonicalRequestEncoder encoder;
    private final IdempotencyProperties properties;

    public FingerprintService(CanonicalRequestEncoder encoder, IdempotencyProperties properties) {
        this.encoder = encoder;
        this.properties = properties;
    }

    public String activeKeyId() { return properties.activeKeyId(); }

    public byte[] fingerprint(Long principal, String operation, Map<String, ?> inputs,
        int version, String keyId) {
        String secret = properties.keys().get(keyId);
        if (secret == null) {
            throw new IllegalStateException("Historical idempotency verifier is unavailable");
        }
        byte[] encoded = encoder.encode(principal, operation, inputs, version);
        byte[] decoded = Base64.getDecoder().decode(secret);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(decoded, "HmacSHA256"));
            return mac.doFinal(encoded);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Idempotency fingerprint calculation failed");
        } finally {
            Arrays.fill(encoded, (byte) 0);
            Arrays.fill(decoded, (byte) 0);
        }
    }
}
