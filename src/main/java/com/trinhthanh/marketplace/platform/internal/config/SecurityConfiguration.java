package com.trinhthanh.marketplace.platform.internal.config;

import com.trinhthanh.marketplace.platform.api.SecurityChainApi;
import com.trinhthanh.marketplace.platform.internal.config.properties.CorsProperties;
import com.trinhthanh.marketplace.platform.internal.config.properties.HttpLimitsProperties;
import com.trinhthanh.marketplace.platform.internal.config.properties.RateLimitProperties;
import com.trinhthanh.marketplace.platform.internal.security.ProblemSecurityHandlers;
import com.trinhthanh.marketplace.platform.internal.security.StatelessApiSecurity;
import jakarta.servlet.DispatcherType;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * The security baseline (security.md): three filter chains here, tried in order, and deny by default. The
 * {@code identity} module adds two in front of the last one: {@code /api/v1/auth/**} and the audience chain for
 * {@code /api/v1/admin|seller|me/**}.
 *
 * <ol>
 *   <li>{@code /actuator/**} (the management port): health and info are open, everything else is denied.
 *   <li>The API documentation, only where {@code springdoc.api-docs.enabled} is on (not in {@code prod}).
 *   <li>The API: anything no earlier chain matched is denied.
 * </ol>
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
@EnableConfigurationProperties({CorsProperties.class, HttpLimitsProperties.class, RateLimitProperties.class})
class SecurityConfiguration {

    private static final Duration CORS_MAX_AGE = Duration.ofHours(1);

    @Bean
    @Order(1)
    SecurityFilterChain managementFilterChain(HttpSecurity http, ProblemSecurityHandlers problemHandlers)
            throws Exception {
        StatelessApiSecurity.stateless(http)
                .securityMatcher("/actuator/**")
                .authorizeHttpRequests(requests -> requests.requestMatchers(
                                "/actuator/health", "/actuator/health/**", "/actuator/info")
                        .permitAll()
                        .anyRequest()
                        .denyAll())
                // The same paths answer on the API port with a 404, so a denial there must carry a code too.
                .exceptionHandling(exceptions ->
                        exceptions.authenticationEntryPoint(problemHandlers).accessDeniedHandler(problemHandlers));
        return http.build();
    }

    /** Swagger UI needs scripts and styles that the API policy forbids, so the docs get their own headers. */
    @Bean
    @Order(2)
    @ConditionalOnProperty(name = "springdoc.api-docs.enabled", havingValue = "true", matchIfMissing = true)
    SecurityFilterChain apiDocsFilterChain(HttpSecurity http) throws Exception {
        StatelessApiSecurity.stateless(http)
                .securityMatcher(
                        "/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml", "/swagger-ui/**", "/swagger-ui.html")
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll());
        return http.build();
    }

    @Bean
    // Last: the catch-all that denies what no earlier chain matched. Module chains (identity: 10 and 20) go in front of
    // it.
    @Order(Ordered.LOWEST_PRECEDENCE)
    SecurityFilterChain apiFilterChain(HttpSecurity http, SecurityChainApi api) throws Exception {
        api.common(http)
                .authorizeHttpRequests(requests -> requests.dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()
                        // Public catalog reads are added here, by the feature that brings them. Deny by default.
                        .requestMatchers(HttpMethod.GET, "/api/v1/categories")
                        .permitAll()
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/products",
                                "/api/v1/products/*",
                                "/api/v1/products/*/reviews",
                                "/api/v1/products/*/review-statistics",
                                "/api/v1/shops/*",
                                "/api/v1/vouchers",
                                "/api/v1/shops/*/vouchers")
                        .permitAll()
                        // /api/v1/auth/** and the admin, seller and me audiences are answered by chains that the
                        // identity module contributes, in front of this one.
                        .anyRequest()
                        .denyAll())
                .oauth2ResourceServer(api.bearerToken());
        return http.build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(CorsProperties properties) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(properties.allowedOrigins());
        configuration.setAllowedMethods(List.of(
                HttpMethod.GET.name(),
                HttpMethod.POST.name(),
                HttpMethod.PUT.name(),
                HttpMethod.PATCH.name(),
                HttpMethod.DELETE.name(),
                HttpMethod.OPTIONS.name()));
        configuration.setAllowedHeaders(
                List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE, HttpHeaders.ACCEPT, "Idempotency-Key"));
        // A browser script can read Retry-After on a 423 or 429 only when it is exposed.
        configuration.setExposedHeaders(List.of(HttpHeaders.RETRY_AFTER));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(CORS_MAX_AGE);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
