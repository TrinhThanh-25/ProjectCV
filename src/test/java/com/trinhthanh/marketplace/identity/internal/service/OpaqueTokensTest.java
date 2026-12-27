package com.trinhthanh.marketplace.identity.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class OpaqueTokensTest {

    @Test
    @DisplayName("A token is 256 random bits, URL-safe, and never repeats")
    void generate() {
        String a = OpaqueTokens.generate();
        assertThat(a).matches("[A-Za-z0-9_-]{43}");
        assertThat(OpaqueTokens.generate()).isNotEqualTo(a);
    }

    @Test
    @DisplayName("The hash is SHA-256 in lowercase hex")
    void hash() {
        assertThat(OpaqueTokens.hash("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }
}
