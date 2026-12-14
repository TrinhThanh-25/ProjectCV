package com.trinhthanh.marketplace.identity.internal.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.trinhthanh.marketplace.identity.internal.config.properties.JwtProperties;
import com.trinhthanh.marketplace.identity.internal.security.JwtKeyRing;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.mock.env.MockEnvironment;

/** The key-ring bean decides from the active profile whether a missing signing key is generated or fatal. */
class JwtKeyRingProfileTest {

    private static final JwtProperties NO_KEYS = new JwtProperties(Map.of(), Map.of(), null, null);

    private static JwtKeyRing keyRingUnder(String... profiles) {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(profiles);
        return new JwtConfiguration().jwtKeyRing(NO_KEYS, new DefaultResourceLoader(), environment);
    }

    @ParameterizedTest
    @ValueSource(strings = {"prod", "test", "default"})
    @DisplayName("Outside local, startup fails when no signing key is configured")
    void missingKeyFailsOutsideLocal(String profile) {
        // when / then
        assertThatThrownBy(() -> keyRingUnder(profile))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("private-keys");
    }

    @Test
    @DisplayName("Under local, a missing signing key is replaced by an ephemeral pair")
    void localGeneratesAnEphemeralKey() {
        // when
        JwtKeyRing ring = keyRingUnder("local");

        // then
        assertThat(ring.activeKid()).isEqualTo(JwtKeyRing.EPHEMERAL_KID);
    }
}
