package com.trinhthanh.marketplace.testsupport;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * RSA keys generated in memory for the test JVM, and a builder for access tokens signed with them. No key is
 * committed (security.md#secrets). Two keys are configured, to exercise rotation by {@code kid}; a third is not.
 */
public final class TestJwt {

    public static final String KID = "test-key-1";
    public static final String ROTATED_KID = "test-key-2";
    public static final String UNCONFIGURED_KID = "test-key-unconfigured";

    private static final Map<String, KeyPair> KEYS =
            Map.of(KID, generate(), ROTATED_KID, generate(), UNCONFIGURED_KID, generate());

    private TestJwt() {}

    /** The configured keys as {@code marketplace.security.jwt.public-keys} values: kid to inline PEM. */
    public static Map<String, String> configuredPublicKeys() {
        return Map.of(KID, publicKeyPem(KID), ROTATED_KID, publicKeyPem(ROTATED_KID));
    }

    /** The private key of a configured kid as PKCS#8 PEM, for {@code marketplace.security.jwt.private-keys}. */
    public static String privateKeyPem(String kid) {
        String body = Base64.getMimeEncoder(64, new byte[] {'\n'})
                .encodeToString(KEYS.get(kid).getPrivate().getEncoded());
        return "-----BEGIN PRIVATE KEY-----\n" + body + "\n-----END PRIVATE KEY-----";
    }

    public static RSAPublicKey publicKey(String kid) {
        return (RSAPublicKey) KEYS.get(kid).getPublic();
    }

    public static String publicKeyPem(String kid) {
        String body = Base64.getMimeEncoder(64, new byte[] {'\n'})
                .encodeToString(publicKey(kid).getEncoded());
        return "-----BEGIN PUBLIC KEY-----\n" + body + "\n-----END PUBLIC KEY-----";
    }

    /** A token that is valid at the fixed clock: issued now, expiring in 15 minutes, for a buyer. */
    public static Builder token() {
        return new Builder();
    }

    public static final class Builder {

        private String kid = KID;
        private @Nullable String signedBy;
        private JWSAlgorithm algorithm = JWSAlgorithm.RS256;
        private @Nullable String subject = UUID.randomUUID().toString();
        private @Nullable String sessionId = UUID.randomUUID().toString();
        private @Nullable List<?> roles = List.of("BUYER");
        // The decoder requires iss under every profile, so a default token carries the default issuer.
        private @Nullable String issuer = "marketplace";
        private Instant issuedAt = TestInfrastructure.NOW;
        private @Nullable Instant expiresAt = TestInfrastructure.NOW.plus(Duration.ofMinutes(15));
        private @Nullable Instant notBefore;
        private boolean withKid = true;
        private @Nullable String rolesAsText;

        public Builder kid(String kid) {
            this.kid = kid;
            return this;
        }

        /** Signs with the key of another {@code kid} than the one in the header: a forged token. */
        public Builder signedBy(String signingKid) {
            this.signedBy = signingKid;
            return this;
        }

        public Builder withoutKid() {
            this.withKid = false;
            return this;
        }

        /** The header algorithm. The signature is always RSA, so RS384 makes a token that is not RS256. */
        public Builder algorithm(JWSAlgorithm algorithm) {
            this.algorithm = algorithm;
            return this;
        }

        public Builder subject(@Nullable String subject) {
            this.subject = subject;
            return this;
        }

        public Builder sessionId(@Nullable String sessionId) {
            this.sessionId = sessionId;
            return this;
        }

        public Builder roles(String... roles) {
            this.roles = List.of(roles);
            return this;
        }

        public Builder roles(@Nullable List<?> roles) {
            this.roles = roles;
            return this;
        }

        public Builder rolesAsText(String text) {
            this.rolesAsText = text;
            return this;
        }

        public Builder issuer(@Nullable String issuer) {
            this.issuer = issuer;
            return this;
        }

        public Builder expiresAt(Instant expiresAt) {
            this.expiresAt = expiresAt;
            return this;
        }

        /** A token that never expires: no {@code exp} claim. */
        public Builder withoutExpiry() {
            this.expiresAt = null;
            return this;
        }

        public Builder notBefore(Instant notBefore) {
            this.notBefore = notBefore;
            return this;
        }

        public Builder issuedAt(Instant issuedAt) {
            this.issuedAt = issuedAt;
            return this;
        }

        public String build() {
            JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder().issueTime(Date.from(issuedAt));
            if (expiresAt != null) {
                claims.expirationTime(Date.from(expiresAt));
            }
            if (notBefore != null) {
                claims.notBeforeTime(Date.from(notBefore));
            }
            if (subject != null) {
                claims.subject(subject);
            }
            if (sessionId != null) {
                claims.claim("sid", sessionId);
            }
            if (rolesAsText != null) {
                claims.claim("roles", rolesAsText);
            } else if (roles != null) {
                claims.claim("roles", roles);
            }
            if (issuer != null) {
                claims.issuer(issuer);
            }
            JWSHeader.Builder header = new JWSHeader.Builder(algorithm);
            if (withKid) {
                header.keyID(kid);
            }
            try {
                SignedJWT jwt = new SignedJWT(header.build(), claims.build());
                jwt.sign(new RSASSASigner((RSAPrivateKey)
                        KEYS.get(signedBy == null ? kid : signedBy).getPrivate()));
                return jwt.serialize();
            } catch (JOSEException e) {
                throw new IllegalStateException("Cannot sign the test token", e);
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
