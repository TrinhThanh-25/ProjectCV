package com.trinhthanh.marketplace.platform.internal.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.trinhthanh.marketplace.testsupport.TestJwt;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.ResourceLoader;

class JwtKeyRingTest {

    private static final ResourceLoader LOADER = new DefaultResourceLoader();

    private static JwtKeyRing ring(Map<String, String> privateKeys, @Nullable String activeKid, boolean ephemeral) {
        return JwtKeyRing.create(Map.of(), privateKeys, activeKid, ephemeral, LOADER);
    }

    @Test
    @DisplayName("One configured private key is the active one, and its public half verifies")
    void singleKey() {
        // when
        JwtKeyRing ring = ring(Map.of(TestJwt.KID, TestJwt.privateKeyPem(TestJwt.KID)), null, false);

        // then
        assertThat(ring.activeKid()).isEqualTo(TestJwt.KID);
        assertThat(ring.verificationKeys()).containsOnlyKeys(TestJwt.KID);
        assertThat(ring.verificationKeys().get(TestJwt.KID)).isEqualTo(TestJwt.publicKey(TestJwt.KID));
    }

    @Test
    @DisplayName("With several keys every one verifies, and only the named active kid signs")
    void severalKeys() {
        // given
        Map<String, String> keys = Map.of(
                TestJwt.KID, TestJwt.privateKeyPem(TestJwt.KID),
                TestJwt.ROTATED_KID, TestJwt.privateKeyPem(TestJwt.ROTATED_KID));

        // when
        JwtKeyRing ring = ring(keys, TestJwt.ROTATED_KID, false);

        // then
        assertThat(ring.activeKid()).isEqualTo(TestJwt.ROTATED_KID);
        assertThat(ring.verificationKeys()).containsOnlyKeys(TestJwt.KID, TestJwt.ROTATED_KID);
        assertThatThrownBy(() -> ring(keys, null, false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("active-kid");
        assertThatThrownBy(() -> ring(keys, "missing", false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("missing");
    }

    @Test
    @DisplayName("Public keys from configuration verify next to the private ones")
    void publicKeysAreKept() {
        // when
        JwtKeyRing ring = JwtKeyRing.create(
                Map.of(TestJwt.ROTATED_KID, TestJwt.publicKeyPem(TestJwt.ROTATED_KID)),
                Map.of(TestJwt.KID, TestJwt.privateKeyPem(TestJwt.KID)),
                null,
                false,
                LOADER);

        // then
        assertThat(ring.verificationKeys()).containsOnlyKeys(TestJwt.KID, TestJwt.ROTATED_KID);
    }

    @Test
    @DisplayName("With no private key, local generates an ephemeral pair and anywhere else fails to start")
    void ephemeralKeyOnlyUnderLocal() {
        // when
        JwtKeyRing local = ring(Map.of(), null, true);

        // then
        assertThat(local.activeKid()).isEqualTo(JwtKeyRing.EPHEMERAL_KID);
        assertThat(local.verificationKeys()).containsOnlyKeys(JwtKeyRing.EPHEMERAL_KID);
        assertThatThrownBy(() -> ring(Map.of(), null, false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("private-keys");
    }

    @Test
    @DisplayName("A private key that cannot be read fails with a message that names the kid and not the key")
    void unreadableKey() {
        // when / then
        assertThatThrownBy(() -> ring(
                        Map.of("broken", "-----BEGIN PRIVATE KEY-----\nnope\n-----END PRIVATE KEY-----"), null, false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("broken")
                .hasMessageNotContaining("nope");
    }
}
