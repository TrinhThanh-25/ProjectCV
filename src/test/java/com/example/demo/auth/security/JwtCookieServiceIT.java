package com.example.demo.auth.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.auth.service.JwtCookieService;
import com.example.demo.config.ServiceIntegrationSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;

class JwtCookieServiceIT extends ServiceIntegrationSupport {

    @Autowired
    JwtCookieService service;

    @Test
    void writeAccessToken_shouldUseTestProfileCookieConfigurationAndJwtLifetime() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        service.writeAccessToken(response, "signed-token");

        assertThat(response.getHeader(HttpHeaders.SET_COOKIE))
            .contains(
                "access_token=signed-token",
                "HttpOnly",
                "Max-Age=900",
                "SameSite=Lax",
                "Path=/"
            )
            .doesNotContain("; Secure");
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
    }

    @Test
    void clearAccessToken_shouldExpireConfiguredCookie() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        service.clearAccessToken(response);

        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).contains(
            "Max-Age=0",
            "HttpOnly",
            "SameSite=Lax",
            "Path=/"
        );
    }
}
