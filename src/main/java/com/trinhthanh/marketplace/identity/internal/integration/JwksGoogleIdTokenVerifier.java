package com.trinhthanh.marketplace.identity.internal.integration;

import com.trinhthanh.marketplace.identity.internal.integration.exception.GoogleKeysUnavailableException;
import com.trinhthanh.marketplace.identity.internal.integration.exception.GoogleTokenRejectedException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.MappedJwtClaimSetConverter;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.web.client.RestTemplate;

/**
 * Verifies the RS256 signature of a Google ID token against Google's JWKS (ADR-0028). The key set is cached, and refetched
 * when a token names a {@code kid} that is not in it. This decoder is separate from the one that verifies our own access
 * tokens and is never used as a resource-server decoder.
 *
 * <p>It checks the signature and nothing else: the decoder's own validators are switched off, because the issuer, the
 * audience, the expiry and {@code email_verified} are checked in our code, on the claims it returns.
 */
public final class JwksGoogleIdTokenVerifier implements GoogleIdTokenVerifier {

    private final JwtDecoder decoder;

    // RestTemplate is marked for removal in Spring Framework 7, but NimbusJwtDecoder.restOperations accepts only a
    // RestOperations, and RestTemplate is the only way to set the connect and read timeouts that security.md requires.
    @SuppressWarnings("removal")
    public JwksGoogleIdTokenVerifier(String jwksUri, Duration connectTimeout, Duration readTimeout) {
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(connectTimeout);
        requests.setReadTimeout(readTimeout);
        NimbusJwtDecoder nimbus = NimbusJwtDecoder.withJwkSetUri(jwksUri)
                .restOperations(new RestTemplate(requests))
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();
        nimbus.setJwtValidator(jwt -> OAuth2TokenValidatorResult.success());
        // Google writes the issuer both as a URL and as a bare host, so it stays a string and is compared by the
        // caller.
        Map<String, Converter<Object, ?>> asText = Map.of(JwtClaimNames.ISS, Object::toString);
        nimbus.setClaimSetConverter(MappedJwtClaimSetConverter.withDefaults(asText));
        this.decoder = nimbus;
    }

    @Override
    public GoogleIdToken verify(String idToken) {
        Jwt jwt;
        try {
            jwt = decoder.decode(idToken);
        } catch (BadJwtException e) {
            throw new GoogleTokenRejectedException("signature");
        } catch (JwtException e) {
            throw new GoogleKeysUnavailableException("Google's signing keys cannot be fetched", e);
        }
        List<String> audience = jwt.getAudience() == null ? List.of() : jwt.getAudience();
        return new GoogleIdToken(
                jwt.getClaimAsString(JwtClaimNames.ISS),
                audience,
                jwt.getExpiresAt(),
                jwt.getSubject(),
                jwt.getClaimAsString("email"),
                isTrue(jwt.getClaim("email_verified")),
                jwt.getClaimAsString("name"));
    }

    /** Google sends a boolean, and has sent the text "true". Anything else, or nothing, is not verified. */
    private static boolean isTrue(@Nullable Object claim) {
        return Boolean.TRUE.equals(claim) || "true".equals(claim);
    }
}
