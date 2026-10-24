package com.example.demo.auth.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.auth.service.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;

@ExtendWith(MockitoExtension.class)
class JwtCookieServiceImplTest {

    @Mock
    JwtService jwtService;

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
}
