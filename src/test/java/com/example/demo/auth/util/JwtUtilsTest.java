package com.example.demo.auth.util;

import static com.example.demo.testdata.auth.AuthTestData.jwt;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class JwtUtilsTest {

    @ParameterizedTest(name = "userId={0}")
    @ValueSource(longs = { 1L, 2147483648L })
    void getUserId_shouldReadNumericClaimAsLong(long userId) {
        assertThat(JwtUtils.getUserId(jwt(userId))).isEqualTo(userId);
    }

    @Test
    void getUserId_shouldAcceptNumericStringClaim() {
        assertThat(JwtUtils.getUserId(jwt("42"))).isEqualTo(42L);
    }

    @Test
    void getUserId_shouldRejectNonNumericClaim() {
        assertThrows(NumberFormatException.class, () -> JwtUtils.getUserId(jwt("invalid")));
    }
}
