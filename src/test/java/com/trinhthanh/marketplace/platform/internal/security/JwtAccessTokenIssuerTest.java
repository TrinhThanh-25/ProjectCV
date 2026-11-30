package com.trinhthanh.marketplace.platform.internal.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jwt.SignedJWT;
import com.trinhthanh.marketplace.platform.IssuedAccessToken;
import com.trinhthanh.marketplace.platform.internal.config.JwtProperties;
import com.trinhthanh.marketplace.shared.id.SessionId;
import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.shared.security.Role;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import com.trinhthanh.marketplace.testsupport.TestJwt;
import java.text.ParseException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.security.oauth2.jwt.Jwt;

class JwtAccessTokenIssuerTest {

    private static final UserId USER = new UserId(UUID.randomUUID());
    private static final SessionId SESSION = new SessionId(UUID.randomUUID());

    private static JwtKeyRing keys() {
        return JwtKeyRing.create(
                Map.of(),
                Map.of(TestJwt.KID, TestJwt.privateKeyPem(TestJwt.KID)),
                null,
                false,
                new DefaultResourceLoader());
    }

    private static JwtAccessTokenIssuer issuer(@Nullable String issuer) {
        return new JwtAccessTokenIssuer(
                keys(), new JwtProperties(Map.of(), Map.of(), null, issuer), TestInfrastructure.FIXED);
    }

    @Test
    @DisplayName(
            "The token carries sub, roles, sid, iss, iat and exp, is signed RS256 with the active kid, and expires in 15 minutes")
    void claimsAndHeader() throws ParseException {
        // when
        IssuedAccessToken token = issuer(null).issue(USER, Set.of(Role.SELLER, Role.BUYER), SESSION);

        // then
        SignedJWT jwt = SignedJWT.parse(token.value());
        assertThat(jwt.getHeader().getAlgorithm().getName()).isEqualTo("RS256");
        assertThat(jwt.getHeader().getKeyID()).isEqualTo(TestJwt.KID);
        assertThat(jwt.getJWTClaimsSet().getClaims())
                .containsOnlyKeys("sub", "roles", "sid", "iss", "iat", "exp")
                .containsEntry("sub", USER.value().toString())
                .containsEntry("sid", SESSION.value().toString())
                .containsEntry("iss", "marketplace")
                .containsEntry("roles", List.of("BUYER", "SELLER"));
        assertThat(jwt.getJWTClaimsSet().getIssueTime().toInstant()).isEqualTo(TestInfrastructure.NOW);
        assertThat(jwt.getJWTClaimsSet().getExpirationTime().toInstant())
                .isEqualTo(TestInfrastructure.NOW.plus(Duration.ofMinutes(15)));
        assertThat(token.expiresInSeconds()).isEqualTo(900);
    }

    @Test
    @DisplayName("A configured issuer is used, and the decoder accepts the token it issued")
    void configuredIssuerVerifies() {
        // given
        JwtKeyRing keys = keys();
        JwtAccessTokenIssuer issuer = issuer("https://api.example.test");

        // when
        Jwt decoded = new KidJwtDecoder(keys.verificationKeys(), "https://api.example.test", TestInfrastructure.FIXED)
                .decode(issuer.issue(USER, Set.of(Role.BUYER), SESSION).value());

        // then
        assertThat(decoded.getSubject()).isEqualTo(USER.value().toString());
        assertThat(decoded.getIssuer()).hasToString("https://api.example.test");
    }
}
