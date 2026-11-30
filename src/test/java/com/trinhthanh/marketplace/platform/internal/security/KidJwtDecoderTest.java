package com.trinhthanh.marketplace.platform.internal.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import com.trinhthanh.marketplace.testsupport.TestJwt;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidationException;

class KidJwtDecoderTest {

    private static final Map<String, RSAPublicKey> KEYS = Map.of(
            TestJwt.KID, TestJwt.publicKey(TestJwt.KID), TestJwt.ROTATED_KID, TestJwt.publicKey(TestJwt.ROTATED_KID));

    private final KidJwtDecoder decoder = new KidJwtDecoder(KEYS, "marketplace", TestInfrastructure.FIXED);

    @Test
    @DisplayName("Accepts an RS256 token signed by the key its kid names")
    void acceptsValidToken() {
        // given
        String subject = UUID.randomUUID().toString();

        // when
        Jwt jwt = decoder.decode(TestJwt.token().subject(subject).build());

        // then
        assertThat(jwt.getSubject()).isEqualTo(subject);
        assertThat(jwt.getHeaders()).containsEntry("kid", TestJwt.KID);
    }

    @Test
    @DisplayName("During rotation, a token signed by either configured key is accepted")
    void acceptsEveryConfiguredKey() {
        // when / then
        assertThat(decoder.decode(TestJwt.token().kid(TestJwt.ROTATED_KID).build()))
                .isNotNull();
        assertThat(decoder.decode(TestJwt.token().kid(TestJwt.KID).build())).isNotNull();
    }

    @Test
    @DisplayName("Rejects a kid that is not configured, even with a valid signature from its own key")
    void rejectsUnknownKid() {
        // given
        String token = TestJwt.token().kid(TestJwt.UNCONFIGURED_KID).build();

        // when / then
        assertThatThrownBy(() -> decoder.decode(token))
                .isInstanceOf(BadJwtException.class)
                .hasMessageContaining("Unknown signing key");
    }

    @Test
    @DisplayName("Rejects a token with no kid header")
    void rejectsMissingKid() {
        // when / then
        assertThatThrownBy(() -> decoder.decode(TestJwt.token().withoutKid().build()))
                .isInstanceOf(BadJwtException.class)
                .hasMessageContaining("kid");
    }

    @Test
    @DisplayName("Rejects a token whose signature is from another key than its kid names")
    void rejectsForgedSignature() {
        // given
        String forged =
                TestJwt.token().kid(TestJwt.KID).signedBy(TestJwt.ROTATED_KID).build();

        // when / then
        assertThatThrownBy(() -> decoder.decode(forged)).isInstanceOf(BadJwtException.class);
    }

    @Test
    @DisplayName("Rejects any algorithm but RS256")
    void rejectsOtherAlgorithms() {
        // when / then
        assertThatThrownBy(() -> decoder.decode(
                        TestJwt.token().algorithm(JWSAlgorithm.RS384).build()))
                .isInstanceOf(BadJwtException.class)
                .hasMessageContaining("RS256");
    }

    @Test
    @DisplayName("Rejects an unsigned token")
    void rejectsUnsignedToken() {
        // given
        String unsigned = new PlainJWT(new JWTClaimsSet.Builder().subject("x").build()).serialize();

        // when / then
        assertThatThrownBy(() -> decoder.decode(unsigned)).isInstanceOf(BadJwtException.class);
    }

    @Test
    @DisplayName("Rejects text that is not a JWT")
    void rejectsGarbage() {
        // when / then
        assertThatThrownBy(() -> decoder.decode("not.a.jwt")).isInstanceOf(BadJwtException.class);
    }

    @Test
    @DisplayName("Rejects an expired token, judged by the application clock")
    void rejectsExpiredToken() {
        // given
        String expired = TestJwt.token()
                .issuedAt(TestInfrastructure.NOW.minus(Duration.ofHours(1)))
                .expiresAt(TestInfrastructure.NOW.minus(Duration.ofMinutes(5)))
                .build();

        // when / then
        assertThatThrownBy(() -> decoder.decode(expired)).isInstanceOf(JwtValidationException.class);
    }

    @Test
    @DisplayName("Rejects a token with no exp claim, which would never expire")
    void rejectsTokenWithoutExpiry() {
        // when / then
        assertThatThrownBy(() -> decoder.decode(TestJwt.token().withoutExpiry().build()))
                .isInstanceOf(JwtValidationException.class)
                .hasMessageContaining("exp");
    }

    @Test
    @DisplayName("Allows 60 seconds of clock skew on exp and nbf, and no more")
    void appliesClockSkew() {
        // given
        Duration withinSkew = Duration.ofSeconds(30);
        Duration beyondSkew = Duration.ofMinutes(2);

        // when / then
        Instant issuedEarlier = TestInfrastructure.NOW.minus(Duration.ofMinutes(20));
        assertThat(decoder.decode(TestJwt.token()
                        .issuedAt(issuedEarlier)
                        .expiresAt(TestInfrastructure.NOW.minus(withinSkew))
                        .build()))
                .isNotNull();
        assertThat(decoder.decode(TestJwt.token()
                        .notBefore(TestInfrastructure.NOW.plus(withinSkew))
                        .build()))
                .isNotNull();
        assertThatThrownBy(() -> decoder.decode(TestJwt.token()
                        .issuedAt(issuedEarlier)
                        .expiresAt(TestInfrastructure.NOW.minus(beyondSkew))
                        .build()))
                .isInstanceOf(JwtValidationException.class);
        assertThatThrownBy(() -> decoder.decode(TestJwt.token()
                        .notBefore(TestInfrastructure.NOW.plus(beyondSkew))
                        .build()))
                .isInstanceOf(JwtValidationException.class);
    }

    @Test
    @DisplayName("Only tokens from the configured issuer are accepted, and a token with no issuer is refused")
    void checksTheIssuer() {
        // given
        KidJwtDecoder withIssuer = new KidJwtDecoder(KEYS, "https://issuer.example", TestInfrastructure.FIXED);

        // when / then
        assertThat(withIssuer.decode(
                        TestJwt.token().issuer("https://issuer.example").build()))
                .isNotNull();
        assertThatThrownBy(() -> withIssuer.decode(
                        TestJwt.token().issuer("https://other.example").build()))
                .isInstanceOf(JwtValidationException.class);
        assertThatThrownBy(() -> withIssuer.decode(TestJwt.token().build())).isInstanceOf(JwtValidationException.class);
        assertThatThrownBy(() -> withIssuer.decode(TestJwt.token().issuer(null).build()))
                .isInstanceOf(JwtValidationException.class);
    }
}
