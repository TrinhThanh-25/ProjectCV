package com.trinhthanh.marketplace.platform.internal.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.trinhthanh.marketplace.platform.AccessTokenApi;
import com.trinhthanh.marketplace.platform.IssuedAccessToken;
import com.trinhthanh.marketplace.platform.internal.config.JwtProperties;
import com.trinhthanh.marketplace.shared.id.SessionId;
import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.shared.security.Role;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Signs access tokens (security.md#access-token): RS256 with the active key's {@code kid}, valid for 15 minutes, with
 * the claims {@code sub}, {@code roles}, {@code sid}, {@code iss}, {@code iat} and {@code exp}, and no PII.
 */
@Component
public final class JwtAccessTokenIssuer implements AccessTokenApi {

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

    @Override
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
