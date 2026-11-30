package com.trinhthanh.marketplace.platform.internal.security;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.RSAPublicKeySpec;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;
import org.springframework.core.io.ResourceLoader;
import org.springframework.security.converter.RsaKeyConverters;

/**
 * The access-token keys in use (security.md#secrets): every key verifies, one active key signs. Public keys come from
 * configuration, and so do the public halves of the private keys. Under {@code local}, when no private key is
 * configured, an ephemeral pair is generated at startup, so no private key is ever committed.
 */
public final class JwtKeyRing {

    /** The {@code kid} of the pair generated when nothing is configured under {@code local}. */
    public static final String EPHEMERAL_KID = "local-ephemeral";

    private static final String PEM_MARKER = "-----BEGIN";
    private static final int MIN_KEY_BITS = 2048;

    private final Map<String, RSAPublicKey> verificationKeys;
    private final String activeKid;
    private final RSAPrivateKey activeKey;

    private JwtKeyRing(Map<String, RSAPublicKey> verificationKeys, String activeKid, RSAPrivateKey activeKey) {
        this.verificationKeys = Map.copyOf(verificationKeys);
        this.activeKid = activeKid;
        this.activeKey = activeKey;
    }

    /**
     * Builds the key ring from the configured public and private keys.
     *
     * @param publicKeys kid to X.509 PEM, inline or a resource location
     * @param privateKeys kid to PKCS#8 PEM, inline or a resource location
     * @param configuredActiveKid the kid that signs, or null to use the only private key
     * @param generateEphemeral whether to generate a pair when no private key is configured ({@code local} only)
     */
    public static JwtKeyRing create(
            Map<String, String> publicKeys,
            Map<String, String> privateKeys,
            @Nullable String configuredActiveKid,
            boolean generateEphemeral,
            ResourceLoader resourceLoader) {
        Map<String, RSAPublicKey> verification = new TreeMap<>(PublicKeys.parse(publicKeys, resourceLoader));
        Map<String, RSAPrivateKey> signing = new TreeMap<>();
        privateKeys.forEach((kid, value) -> {
            RSAPrivateKey key = readPrivate(kid, value, resourceLoader);
            signing.put(kid, key);
            verification.put(kid, publicHalf(kid, key));
        });
        if (signing.isEmpty() && generateEphemeral) {
            KeyPair pair = generate();
            signing.put(EPHEMERAL_KID, (RSAPrivateKey) pair.getPrivate());
            verification.put(EPHEMERAL_KID, (RSAPublicKey) pair.getPublic());
        }
        if (signing.isEmpty()) {
            throw new IllegalStateException("No JWT signing key is configured. Set "
                    + "marketplace.security.jwt.private-keys.<kid> to a PKCS#8 PEM, and active-kid when there are "
                    + "several. Public keys go in marketplace.security.jwt.public-keys.<kid>.");
        }
        String active = activeKidOf(configuredActiveKid, signing);
        return new JwtKeyRing(verification, active, Objects.requireNonNull(signing.get(active)));
    }

    public Map<String, RSAPublicKey> verificationKeys() {
        return verificationKeys;
    }

    public String activeKid() {
        return activeKid;
    }

    public RSAPrivateKey activeKey() {
        return activeKey;
    }

    private static String activeKidOf(@Nullable String configured, Map<String, RSAPrivateKey> signing) {
        if (configured != null && !configured.isBlank()) {
            if (!signing.containsKey(configured)) {
                throw new IllegalStateException("The active JWT kid '" + configured + "' has no private key");
            }
            return configured;
        }
        if (signing.size() == 1) {
            return signing.keySet().iterator().next();
        }
        throw new IllegalStateException(
                "Several JWT private keys are configured: set marketplace.security.jwt.active-kid");
    }

    private static RSAPrivateKey readPrivate(String kid, String value, ResourceLoader resourceLoader) {
        try (InputStream pem = open(value.strip(), resourceLoader)) {
            RSAPrivateKey key = RsaKeyConverters.pkcs8().convert(pem);
            if (key.getModulus().bitLength() < MIN_KEY_BITS) {
                throw new IllegalStateException("The key is shorter than " + MIN_KEY_BITS + " bits");
            }
            return key;
        } catch (IOException | RuntimeException e) {
            // The message names the kid, never the value: it may be a path or key material.
            throw new IllegalStateException(
                    "The JWT private key for kid '" + kid + "' cannot be read as a PKCS#8 PEM RSA key of at least "
                            + MIN_KEY_BITS + " bits",
                    e);
        }
    }

    private static InputStream open(String value, ResourceLoader resourceLoader) throws IOException {
        if (value.startsWith(PEM_MARKER)) {
            return new ByteArrayInputStream(value.getBytes(StandardCharsets.UTF_8));
        }
        return resourceLoader.getResource(value).getInputStream();
    }

    private static RSAPublicKey publicHalf(String kid, RSAPrivateKey key) {
        if (!(key instanceof RSAPrivateCrtKey crt)) {
            throw new IllegalStateException("The JWT private key for kid '" + kid + "' is not an RSA CRT key");
        }
        try {
            return (RSAPublicKey) KeyFactory.getInstance("RSA")
                    .generatePublic(new RSAPublicKeySpec(crt.getModulus(), crt.getPublicExponent()));
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("Cannot derive the public key for kid '" + kid + "'", e);
        }
    }

    private static KeyPair generate() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(MIN_KEY_BITS);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("RSA is not available", e);
        }
    }
}
