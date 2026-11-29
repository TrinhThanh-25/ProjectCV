package com.trinhthanh.marketplace.platform.internal.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.trinhthanh.marketplace.testsupport.TestJwt;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.DefaultResourceLoader;

class PublicKeysTest {

    private final DefaultResourceLoader loader = new DefaultResourceLoader();

    @Test
    @DisplayName("Reads an inline PEM public key")
    void readsInlinePem() {
        // when
        var keys = PublicKeys.parse(Map.of(TestJwt.KID, TestJwt.publicKeyPem(TestJwt.KID)), loader);

        // then
        assertThat(keys).containsOnlyKeys(TestJwt.KID);
        assertThat(keys.get(TestJwt.KID)).isEqualTo(TestJwt.publicKey(TestJwt.KID));
    }

    @Test
    @DisplayName("Reads a PEM public key from a resource location")
    void readsResourceLocation(@TempDir Path directory) throws IOException {
        // given
        Path file = directory.resolve("jwt-public.pem");
        Files.writeString(file, TestJwt.publicKeyPem(TestJwt.ROTATED_KID));

        // when
        var keys = PublicKeys.parse(Map.of(TestJwt.ROTATED_KID, file.toUri().toString()), loader);

        // then
        assertThat(keys.get(TestJwt.ROTATED_KID)).isEqualTo(TestJwt.publicKey(TestJwt.ROTATED_KID));
    }

    @Test
    @DisplayName("An unreadable key fails with a message that names the kid and never the value")
    void namesTheKidInTheFailure() {
        // given
        String broken = "-----BEGIN PUBLIC KEY-----\nc2VjcmV0LWRvLW5vdC1sb2c=\n-----END PUBLIC KEY-----";

        // when / then
        assertThatThrownBy(() -> PublicKeys.parse(Map.of("broken-kid", broken), loader))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("broken-kid")
                .hasMessageNotContaining("c2VjcmV0");
    }

    @Test
    @DisplayName("A resource location that does not exist fails the same way")
    void missingFileFails(@TempDir Path directory) {
        // when / then
        assertThatThrownBy(() -> PublicKeys.parse(
                        Map.of("gone", directory.resolve("missing.pem").toUri().toString()), loader))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("gone");
    }

    @Test
    @DisplayName("A key shorter than 2048 bits is refused")
    void refusesWeakKeys() throws Exception {
        // given
        var generator = java.security.KeyPairGenerator.getInstance("RSA");
        generator.initialize(1024);
        String body = java.util.Base64.getEncoder()
                .encodeToString(generator.generateKeyPair().getPublic().getEncoded());
        String weak = String.join("\n", "-----BEGIN PUBLIC KEY-----", body, "-----END PUBLIC KEY-----");

        // when / then
        assertThatThrownBy(() -> PublicKeys.parse(Map.of("weak-kid", weak), loader))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("weak-kid")
                .rootCause()
                .hasMessageContaining("2048");
    }
}
