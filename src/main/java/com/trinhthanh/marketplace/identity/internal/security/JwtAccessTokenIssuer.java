package com.trinhthanh.marketplace.identity.internal.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.trinhthanh.marketplace.identity.api.Role;
import com.trinhthanh.marketplace.identity.id.SessionId;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.config.properties.JwtProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Signs access tokens (security.md#access-token): RS256 with the active key's {@code kid}, valid for 15 minutes, with
 * the claims {@code sub}, {@code roles}, {@code sid}, {@code iss}, {@code iat} and {@code exp}, and no PII.
 */
@Component
public final class JwtAccessTokenIssuer {

    /** The {@code iss} of a token when none is configured. */
    static final String DEFAULT_ISSUER = "marketplace";

    static final Duration LIFETIME = Duration.ofMinutes(15);

    private final JwtKeyRing keys;
    private final String issuer;
    private final Clock clock;

    public JwtAccessTokenIssuer(JwtKeyRing keys, JwtProperties properties, Clock clock) {
        this.keys = keys;
        String configured = properties.issuer();
        this.issuer = configured == null || configured.isBlank() ? DEFAULT_ISSUER : configured;
        this.clock = clock;
    }

    /**
     * The {@code iss} that tokens carry and the decoder requires. Under {@code prod} it must be configured, so the
     * application refuses to start rather than trust a default. Everywhere else it falls back to
     * {@value #DEFAULT_ISSUER}.
     *
     * @throws IllegalStateException under {@code prod} when {@code configured} is null or blank
     */
    public static String resolveIssuer(@Nullable String configured, boolean production) {
        if (configured != null && !configured.isBlank()) {
            return configured;
        }
        if (production) {
            throw new IllegalStateException(
                    "marketplace.security.jwt.issuer must be set under the prod profile (security.md#access-token)");
        }
        return DEFAULT_ISSUER;
    }

    /**
     * Mints a signed access token for a User's Session (security.md#access-token): an RS256 JWT, valid for 15
     * minutes, signed with the active key and carrying the issuer, the User as {@code sub}, the {@code roles} (as the
     * caller knows them now) and the Session as {@code sid}. It holds no email or other personal data. Nothing is
     * stored, so the token cannot be revoked before it expires. A refresh issues a new one.
     */
    public IssuedAccessToken issue(UserId userId, Set<Role> roles, SessionId sessionId) {
        Instant issuedAt = clock.instant();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(userId.value().toString())
                .claim(
                        AccessTokenConverter.ROLES_CLAIM,
                        roles.stream().map(Role::name).sorted().toList())
                .claim(AccessTokenConverter.SESSION_CLAIM, sessionId.value().toString())
                .issuer(issuer)
                .issueTime(Date.from(issuedAt))
                .expirationTime(Date.from(issuedAt.plus(LIFETIME)))
                .build();
        JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.RS256)
                .keyID(keys.activeKid())
                .build();
        try {
            SignedJWT jwt = new SignedJWT(header, claims);
            jwt.sign(new RSASSASigner(keys.activeKey()));
            return new IssuedAccessToken(jwt.serialize(), LIFETIME.toSeconds());
        } catch (JOSEException e) {
            throw new IllegalStateException("Cannot sign the access token", e);
        }
    }
}
