package com.trinhthanh.marketplace.identity.internal.config;

import com.trinhthanh.marketplace.platform.api.SecurityChainApi;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * The filter chain of the audience routes (security.md#authorization): {@code /api/v1/admin/**} needs {@code ADMIN},
 * {@code /api/v1/seller/**} needs {@code SELLER} and {@code /api/v1/me/**} needs any signed-in User. It matches only
 * those three paths, so the deny-all chain in {@code platform} still sees everything else. Order 20: after the
 * management (1), docs (2) and auth (10) chains.
 */
@Configuration(proxyBeanMethods = false)
class AudienceSecurityConfiguration {

    @Bean
    @Order(20)
    SecurityFilterChain audienceFilterChain(HttpSecurity http, SecurityChainApi api) throws Exception {
        api.common(http.securityMatcher("/api/v1/admin/**", "/api/v1/seller/**", "/api/v1/me/**"))
                .authorizeHttpRequests(requests -> requests.dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()
                        .requestMatchers("/api/v1/admin/**")
                        .hasRole("ADMIN")
                        .requestMatchers("/api/v1/seller/**")
                        .hasRole("SELLER")
                        .requestMatchers("/api/v1/me/**")
                        .authenticated()
                        .anyRequest()
                        .denyAll())
                .oauth2ResourceServer(api.bearerToken());
        return http.build();
    }
}
