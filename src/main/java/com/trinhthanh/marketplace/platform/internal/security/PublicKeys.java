package com.trinhthanh.marketplace.platform.internal.security;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.interfaces.RSAPublicKey;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.security.converter.RsaKeyConverters;

/**
 * Reads the configured JWT public keys. A value is either an inline PEM block ({@code -----BEGIN PUBLIC KEY-----})
 * or a resource location ({@code file:/run/secrets/jwt-2026-11.pem}, {@code classpath:...}) holding an X.509 PEM.
 */
public final class PublicKeys {

    private static final String PEM_MARKER = "-----BEGIN";
    private static final int MIN_KEY_BITS = 2048;

    private PublicKeys() {}

    public static Map<String, RSAPublicKey> parse(Map<String, String> configured, ResourceLoader resourceLoader) {
        Map<String, RSAPublicKey> keys = new TreeMap<>();
        configured.forEach((kid, value) -> keys.put(kid, read(kid, value, resourceLoader)));
        return keys;
    }

    private static RSAPublicKey read(String kid, String value, ResourceLoader resourceLoader) {
        try (InputStream pem = open(value.strip(), resourceLoader)) {
            RSAPublicKey key = RsaKeyConverters.x509().convert(pem);
            if (key.getModulus().bitLength() < MIN_KEY_BITS) {
                throw new IllegalStateException("The key is shorter than " + MIN_KEY_BITS + " bits");
            }
            return key;
        } catch (IOException | RuntimeException e) {
            // The message names the kid, never the value: it may be a path or key material.
            throw new IllegalStateException(
                    "The JWT public key for kid '" + kid + "' cannot be read as an X.509 PEM RSA key of at least "
                            + MIN_KEY_BITS + " bits",
                    e);
        }
    }

    private static InputStream open(String value, ResourceLoader resourceLoader) throws IOException {
        if (value.startsWith(PEM_MARKER)) {
            return new ByteArrayInputStream(value.getBytes(StandardCharsets.UTF_8));
        }
        Resource resource = resourceLoader.getResource(value);
        return resource.getInputStream();
    }
}
