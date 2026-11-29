package com.example.demo.auth.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.auth.service.JwtTokenService;
import com.example.demo.auth.service.impl.JwtCookieServiceImpl;
import com.example.demo.auth.dto.response.TokenResponse;
import com.example.demo.auth.exception.InvalidRefreshTokenException;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpServletRequest;

@ExtendWith(MockitoExtension.class)
class JwtCookieServiceImplTest {

    @Mock
    JwtTokenService jwtService;

    @ParameterizedTest(name = "secure={0}, sameSite={1}")
    @CsvSource({ "true,Strict", "false,Lax" })
    void writeAccessToken_shouldWriteConfiguredHttpOnlyCookieAndPreventCaching(
        boolean secure,
        String sameSite
    ) {
        JwtCookieServiceImpl service = new JwtCookieServiceImpl(jwtService, secure, sameSite);
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(jwtService.getAccessTokenExpirationSeconds()).thenReturn(900L);

        service.writeAccessToken(response, "signed-token");

        String header = response.getHeader(HttpHeaders.SET_COOKIE);

        assertThat(header).contains(
            "access_token=signed-token",
            "Path=/",
            "HttpOnly",
            "Max-Age=900",
            "SameSite=" + sameSite
        );
        assertThat(header.contains("; Secure")).isEqualTo(secure);
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        assertThat(response.getHeader(HttpHeaders.PRAGMA)).isEqualTo("no-cache");
    }

    @Test
    void clearAccessToken_shouldExpireCookieUsingSamePathAndSecurityAttributes() {
        JwtCookieServiceImpl service = new JwtCookieServiceImpl(jwtService, true, "Strict");
        MockHttpServletResponse response = new MockHttpServletResponse();

        service.clearAccessToken(response);

        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).contains(
            "access_token=;",
            "Path=/",
            "Max-Age=0",
            "HttpOnly",
            "Secure",
            "SameSite=Strict"
        );
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        assertThat(response.getHeader(HttpHeaders.PRAGMA)).isEqualTo("no-cache");

        verifyNoInteractions(jwtService);
    }

    @ParameterizedTest(name = "secure={0}, sameSite={1}")
    @CsvSource({ "true,Strict", "false,Lax" })
    void writeTokens_shouldWriteBothCookiesWithSeparatePathsAndBoundedRefreshLifetime(
        boolean secure, String sameSite
    ) {
        JwtCookieServiceImpl service = new JwtCookieServiceImpl(jwtService, secure, sameSite);
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(jwtService.getAccessTokenExpirationSeconds()).thenReturn(900L);
        Instant expiry = Instant.now().plus(Duration.ofHours(2));
        TokenResponse tokens = TokenResponse.builder().accessToken("access").refreshToken("refresh")
            .refreshTokenExpiresAt(expiry).build();

        service.writeTokens(response, tokens);

        assertThat(response.getCookies()).hasSize(2);
        assertThat(response.getCookie("access_token").getPath()).isEqualTo("/");
        Cookie refresh = response.getCookie("refresh_token");
        assertThat(refresh.getValue()).isEqualTo("refresh");
        assertThat(refresh.getPath()).isEqualTo("/api/auth");
        assertThat(refresh.isHttpOnly()).isTrue();
        assertThat(refresh.getSecure()).isEqualTo(secure);
        assertThat(refresh.getAttribute("SameSite")).isEqualTo(sameSite);
        assertThat(refresh.getMaxAge()).isBetween(7190, 7200);
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
    }

    @Test
    void clearTokens_shouldExpireBothCookiesUsingTheirOriginalPaths() {
        JwtCookieServiceImpl service = new JwtCookieServiceImpl(jwtService, true, "Lax");
        MockHttpServletResponse response = new MockHttpServletResponse();

        service.clearTokens(response);

        assertThat(response.getCookies()).hasSize(2).allSatisfy(cookie -> {
            assertThat(cookie.getMaxAge()).isZero();
            assertThat(cookie.getValue()).isEmpty();
            assertThat(cookie.isHttpOnly()).isTrue();
            assertThat(cookie.getSecure()).isTrue();
        });
        assertThat(response.getCookie("access_token").getPath()).isEqualTo("/");
        assertThat(response.getCookie("refresh_token").getPath()).isEqualTo("/api/auth");
    }

    @Test
    void getRefreshToken_shouldReadOnlyRefreshCookieAndReturnNullWhenMissing() {
        JwtCookieServiceImpl service = new JwtCookieServiceImpl(jwtService, true, "Lax");
        MockHttpServletRequest request = new MockHttpServletRequest();
        assertThat(service.getRefreshToken(request)).isNull();
        request.setCookies(new Cookie("access_token", "access"));
        assertThat(service.getRefreshToken(request)).isNull();
        request.setCookies(new Cookie("access_token", "access"), new Cookie("refresh_token", "refresh"));

        assertThat(service.getRefreshToken(request)).isEqualTo("refresh");
    }

    @Test
    void getRefreshToken_shouldRejectAmbiguousDuplicateCookies() {
        JwtCookieServiceImpl service = new JwtCookieServiceImpl(jwtService, true, "Lax");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("refresh_token", "first"), new Cookie("refresh_token", "second"));

        assertThrows(InvalidRefreshTokenException.class, () -> service.getRefreshToken(request));
    }
}
