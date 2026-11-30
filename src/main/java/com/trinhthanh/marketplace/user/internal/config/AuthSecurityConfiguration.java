package com.trinhthanh.marketplace.user.internal.config;

import com.trinhthanh.marketplace.platform.SecurityChainApi;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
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

    @Bean
    @Order(10)
    SecurityFilterChain authFilterChain(HttpSecurity http, SecurityChainApi api) throws Exception {
        api.common(http.securityMatcher("/api/v1/auth/**"))
                .authorizeHttpRequests(requests -> requests.dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/register")
                        .permitAll()
                        .anyRequest()
                        .denyAll())
                .oauth2ResourceServer(api.bearerToken());
        return http.build();
    }
}
