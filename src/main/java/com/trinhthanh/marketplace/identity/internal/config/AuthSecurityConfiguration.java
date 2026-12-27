package com.trinhthanh.marketplace.identity.internal.config;

import com.trinhthanh.marketplace.platform.api.SecurityChainApi;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;

/**
 * The filter chain of {@code /api/v1/auth/**} (ADR-0013): register, login, Google sign-in, refresh and Password reset are public, and logout needs an
 * access token. Anything else under the path is denied.
 *
 * <p>Refresh authenticates by its cookie, which is the one ambient credential in the API. It is
 * {@code SameSite=Strict}, sent only to the refresh path, and refresh answers only POST, so a cross-site page cannot
 * make a browser send it, and could not read the response if it did. CSRF protection is therefore off here too.
 */
@Configuration(proxyBeanMethods = false)
class AuthSecurityConfiguration {

    private static final String LOGOUT = "/api/v1/auth/logout";

    @Bean
    @Order(10)
    SecurityFilterChain authFilterChain(HttpSecurity http, SecurityChainApi api) throws Exception {
        api.common(http.securityMatcher("/api/v1/auth/**"))
                .authorizeHttpRequests(requests -> requests.dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/auth/register",
                                "/api/v1/auth/login",
                                "/api/v1/auth/google",
                                "/api/v1/auth/refresh",
                                "/api/v1/auth/password-reset/request",
                                "/api/v1/auth/password-reset")
                        .permitAll()
                        .requestMatchers(HttpMethod.POST, LOGOUT)
                        .authenticated()
                        .anyRequest()
                        .denyAll())
                .oauth2ResourceServer(resourceServer -> {
                    api.bearerToken().customize(resourceServer);
                    resourceServer.bearerTokenResolver(logoutOnly());
                });
        return http.build();
    }

    /**
     * Only logout reads a bearer token. A client that attaches its old access token to login or refresh, which is what
     * a token-refreshing HTTP interceptor does, must not be turned away because that token has expired.
     */
    private static BearerTokenResolver logoutOnly() {
        DefaultBearerTokenResolver delegate = new DefaultBearerTokenResolver();
        return request -> LOGOUT.equals(request.getRequestURI()) ? delegate.resolve(request) : null;
    }
}
