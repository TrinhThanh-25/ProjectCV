package com.trinhthanh.marketplace.platform.internal.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jwt.JWTParser;
import java.security.interfaces.RSAPublicKey;
import java.text.ParseException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/**
 * Verifies RS256 access tokens against the configured public keys, picked by the token's {@code kid} header
 * (security.md#access-token). A token with no {@code kid}, an unknown {@code kid}, or any algorithm but RS256 is
 * rejected before a signature is checked, so keys can be rotated by configuring the new {@code kid} next to the old one.
 */
public final class KidJwtDecoder implements JwtDecoder {

    private final Map<String, JwtDecoder> decoders;

    /**
     * @param issuer the {@code iss} every token must carry, as {@link JwtAccessTokenIssuer#resolveIssuer} resolved it,
     *     so no profile accepts a token of another issuer
     */
    public KidJwtDecoder(Map<String, RSAPublicKey> keysByKid, String issuer, Clock clock) {
        Map<String, JwtDecoder> built = new TreeMap<>();
        keysByKid.forEach((kid, key) -> built.put(kid, decoderFor(key, issuer, clock)));
        this.decoders = Map.copyOf(built);
    }

    @Override
    public Jwt decode(String token) throws JwtException {
        String kid = kidOf(token);
        JwtDecoder decoder = decoders.get(kid);
        if (decoder == null) {
            throw new BadJwtException("Unknown signing key");
        }
        return decoder.decode(token);
    }

    private static String kidOf(String token) {
        JWSHeader header;
        try {
            header = JWTParser.parse(token).getHeader() instanceof JWSHeader jws ? jws : null;
        } catch (ParseException e) {
            throw new BadJwtException("The token is not a readable JWT", e);
        }
        if (header == null || !JWSAlgorithm.RS256.equals(header.getAlgorithm())) {
            throw new BadJwtException("The token is not signed with RS256");
        }
        String kid = header.getKeyID();
        if (kid == null) {
            throw new BadJwtException("The token has no kid header");
        }
        return kid;
    }

    private static OAuth2TokenValidatorResult requireExpiry(Jwt jwt) {
        return jwt.getExpiresAt() == null
                ? OAuth2TokenValidatorResult.failure(
                        new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, "The token has no exp claim", null))
                : OAuth2TokenValidatorResult.success();
    }

    private static JwtDecoder decoderFor(RSAPublicKey key, String issuer, Clock clock) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(key)
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build();
        JwtTimestampValidator timestamps = new JwtTimestampValidator();
        timestamps.setClock(clock);
        List<OAuth2TokenValidator<Jwt>> validators = new ArrayList<>();
        // JwtTimestampValidator skips a token with no exp, which would then never expire (security.md: 15 minutes).
        validators.add(KidJwtDecoder::requireExpiry);
        validators.add(timestamps);
        validators.add(new JwtIssuerValidator(issuer));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(validators));
        return decoder;
    }
}
