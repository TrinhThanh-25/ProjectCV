package com.trinhthanh.marketplace.identity.internal.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.trinhthanh.marketplace.identity.internal.config.properties.JwtProperties;
import com.trinhthanh.marketplace.identity.internal.security.JwtKeyRing;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import com.trinhthanh.marketplace.testsupport.TestJwt;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;

/** The decoder bean always checks {@code iss}, and decides from the active profile whether an unset issuer is fatal. */
class JwtIssuerProfileTest {

    private static JwtDecoder decoderUnder(@Nullable String issuer, String... profiles) {
        JwtProperties properties = new JwtProperties(
                Map.of(), Map.of(TestJwt.KID, TestJwt.privateKeyPem(TestJwt.KID)), TestJwt.KID, issuer);
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(profiles);
        JwtConfiguration configuration = new JwtConfiguration();
        JwtKeyRing keys = configuration.jwtKeyRing(properties, new DefaultResourceLoader(), environment);
        return configuration.jwtDecoder(keys, properties, TestInfrastructure.FIXED, environment);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    @DisplayName("Under prod, startup fails when no issuer is configured")
    void prodRequiresAnIssuer(@Nullable String issuer) {
        // when / then
        assertThatThrownBy(() -> decoderUnder(issuer, "prod"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("marketplace.security.jwt.issuer");
    }

    @Test
    @DisplayName("Under prod, a configured issuer is the only one accepted")
    void prodChecksTheConfiguredIssuer() {
        // given
        JwtDecoder decoder = decoderUnder("https://api.example.test", "prod");

        // when / then
        assertThat(decoder.decode(
                        TestJwt.token().issuer("https://api.example.test").build()))
                .isNotNull();
        assertThatThrownBy(() ->
                        decoder.decode(TestJwt.token().issuer("marketplace").build()))
                .isInstanceOf(JwtValidationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"local", "test", "default"})
    @DisplayName("Outside prod, an unset issuer defaults to marketplace and a token of another issuer is refused")
    void otherProfilesDefaultTheIssuerAndStillCheckIt(String profile) {
        // given
        JwtDecoder decoder = decoderUnder(null, profile);

        // when / then
        assertThat(decoder.decode(TestJwt.token().issuer("marketplace").build()))
                .isNotNull();
        assertThatThrownBy(() -> decoder.decode(
                        TestJwt.token().issuer("https://other.example").build()))
                .isInstanceOf(JwtValidationException.class);
        assertThatThrownBy(() -> decoder.decode(TestJwt.token().issuer(null).build()))
                .as("a token with no iss")
                .isInstanceOf(JwtValidationException.class);
    }
}
