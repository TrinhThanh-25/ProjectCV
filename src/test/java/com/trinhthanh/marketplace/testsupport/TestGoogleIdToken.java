package com.trinhthanh.marketplace.testsupport;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A test stand-in for Google: its own RSA key, the JWKS that key is published in, and a builder for ID tokens signed
 * with it. {@link GoogleKeysTestServer} serves the JWKS, so the application verifies every signature for real. No key
 * is committed (security.md#secrets).
 */
public final class TestGoogleIdToken {

    public static final String KID = "google-test-key-1";
    public static final String WEB_CLIENT_ID = "web-client.apps.googleusercontent.com";
    public static final String MOBILE_CLIENT_ID = "android-client.apps.googleusercontent.com";
    public static final String ISSUER = "https://accounts.google.com";

    private static final KeyPair KEYS = generate();
    private static final KeyPair OTHER_KEYS = generate();

    private TestGoogleIdToken() {}

    /** The JWKS document Google would publish, as JSON. */
    public static String jwks() {
        RSAKey key =
                new RSAKey.Builder((RSAPublicKey) KEYS.getPublic()).keyID(KID).build();
        return new JWKSet(key).toString();
    }

    /** A token that is valid at the fixed clock: a new Google account whose email Google has verified. */
    public static Builder token() {
        return new Builder();
    }

    public static final class Builder {

        private String subject = "google-sub-" + UUID.randomUUID();
        private @Nullable String email = "google-" + UUID.randomUUID() + "@example.com";
        private @Nullable Object emailVerified = true;
        private @Nullable String name = "Test Google User";
        private String audience = WEB_CLIENT_ID;
        private String issuer = ISSUER;
        private Instant expiresAt = TestInfrastructure.NOW.plus(Duration.ofHours(1));
        private boolean signedByOtherKey;

        public Builder subject(String subject) {
            this.subject = subject;
            return this;
        }

        public String subject() {
            return subject;
        }

        public Builder email(@Nullable String email) {
            this.email = email;
            return this;
        }

        public String email() {
            return email == null ? "" : email;
        }

        /** {@code null} leaves the claim out. */
        public Builder emailVerified(@Nullable Boolean emailVerified) {
            this.emailVerified = emailVerified;
            return this;
        }

        /** Google has sent {@code email_verified} as the string {@code "true"} in the past. */
        public Builder emailVerifiedAsText(String text) {
            this.emailVerified = text;
            return this;
        }

        public Builder name(@Nullable String name) {
            this.name = name;
            return this;
        }

        public Builder audience(String audience) {
            this.audience = audience;
            return this;
        }

        public Builder issuer(String issuer) {
            this.issuer = issuer;
            return this;
        }

        public Builder expiresAt(Instant expiresAt) {
            this.expiresAt = expiresAt;
            return this;
        }

        /** Signs with a key Google does not publish: a forged token. */
        public Builder signedByOtherKey() {
            this.signedByOtherKey = true;
            return this;
        }

        public String build() {
            JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                    .issuer(issuer)
                    .subject(subject)
                    .audience(audience)
                    .issueTime(Date.from(TestInfrastructure.NOW))
                    .expirationTime(Date.from(expiresAt));
            if (email != null) {
                claims.claim("email", email);
            }
            if (emailVerified != null) {
                claims.claim("email_verified", emailVerified);
            }
            if (name != null) {
                claims.claim("name", name);
            }
            try {
                SignedJWT jwt = new SignedJWT(
                        new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(KID).build(), claims.build());
                jwt.sign(new RSASSASigner((RSAPrivateKey) (signedByOtherKey ? OTHER_KEYS : KEYS).getPrivate()));
                return jwt.serialize();
            } catch (JOSEException e) {
                throw new IllegalStateException("Cannot sign the test ID token", e);
            }
        }
    }

    private static KeyPair generate() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("RSA is not available", e);
        }
    }
}
