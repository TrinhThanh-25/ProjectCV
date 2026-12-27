package com.trinhthanh.marketplace.identity.internal.service.verification;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Verification codes and their keyed hash (email-verification-and-reset, ticket 02). */
class VerificationCodesTest {

    private final VerificationCodes codes = new VerificationCodes("a-test-secret-of-at-least-32-characters");

    @Test
    @DisplayName("A generated code is exactly 6 digits, zero-padded")
    void generatedCodeIsSixDigits() {
        // given / when / then
        for (int i = 0; i < 2_000; i++) {
            assertThat(codes.generate()).matches("\\d{6}");
        }
    }

    @Test
    @DisplayName("A code matches its own hash and no other code does")
    void matchesOnlyItself() {
        // given
        String hash = codes.hash("123456");

        // when / then
        assertThat(codes.matches("123456", hash)).isTrue();
        assertThat(codes.matches("123457", hash)).isFalse();
    }

    @Test
    @DisplayName("The hash depends on the secret, and is not a plain SHA-256 of the code")
    void hashIsKeyed() throws Exception {
        // given
        String plain = HexFormat.of()
                .formatHex(MessageDigest.getInstance("SHA-256").digest("123456".getBytes(StandardCharsets.UTF_8)));

        // when
        String hash = codes.hash("123456");
        String otherServerHash = new VerificationCodes("another-secret-of-at-least-32-characters").hash("123456");

        // then
        assertThat(hash).isNotEqualTo(plain).isNotEqualTo(otherServerHash).hasSize(64);
    }
}
