package com.trinhthanh.marketplace.platform.internal.config;

import com.trinhthanh.marketplace.platform.internal.error.ProblemResponseWriter;
import com.trinhthanh.marketplace.platform.internal.security.AccessTokenConverter;
import com.trinhthanh.marketplace.platform.internal.security.KidJwtDecoder;
import com.trinhthanh.marketplace.platform.internal.security.ProblemSecurityHandlers;
import com.trinhthanh.marketplace.platform.internal.security.PublicKeys;
import com.trinhthanh.marketplace.platform.internal.security.RequestSizeLimitFilter;
import jakarta.servlet.DispatcherType;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ResourceLoader;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

/**
 * The security baseline (security.md): three filter chains, tried in order, and deny by default.
 *
 * <ol>
 *   <li>{@code /actuator/**} (the management port): health and info are open, everything else is denied.
 *   <li>The API documentation, only where {@code springdoc.api-docs.enabled} is on (not in {@code prod}).
 *   <li>The API: stateless RS256 bearer tokens, URL rules per audience, and anything else denied.
 * </ol>
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
@EnableConfigurationProperties({JwtProperties.class, CorsProperties.class, HttpLimitsProperties.class})
class SecurityConfiguration {

    private static final String CONTENT_SECURITY_POLICY = "default-src 'none'; frame-ancestors 'none'";
    private static final Duration HSTS_MAX_AGE = Duration.ofDays(365);
    private static final Duration CORS_MAX_AGE = Duration.ofHours(1);

    @Bean
    @Order(1)
    SecurityFilterChain managementFilterChain(HttpSecurity http, ProblemSecurityHandlers problemHandlers)
            throws Exception {
        stateless(http)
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
        stateless(http)
                .securityMatcher(
                        "/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml", "/swagger-ui/**", "/swagger-ui.html")
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll());
        return http.build();
    }

    @Bean
    @Order(3)
    SecurityFilterChain apiFilterChain(
            HttpSecurity http,
            JwtDecoder jwtDecoder,
            ProblemSecurityHandlers problemHandlers,
            ProblemResponseWriter problemWriter,
            HttpLimitsProperties limits)
            throws Exception {
        stateless(http)
                .cors(Customizer.withDefaults())
                .headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY))
                        .httpStrictTransportSecurity(hsts -> hsts.maxAgeInSeconds(HSTS_MAX_AGE.toSeconds())
                                .includeSubDomains(true)
                                // Caddy terminates TLS, so the app sees plain HTTP. Browsers ignore HSTS over HTTP.
                                .requestMatcher(AnyRequestMatcher.INSTANCE))
                        .referrerPolicy(
                                referrer -> referrer.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                        .frameOptions(frame -> frame.deny()))
                .addFilterAfter(
                        new RequestSizeLimitFilter(limits.maxRequestBodySize().toBytes(), problemWriter),
                        CorsFilter.class)
                .authorizeHttpRequests(requests -> requests.dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()
                        .requestMatchers("/api/v1/admin/**")
                        .hasRole("ADMIN")
                        .requestMatchers("/api/v1/seller/**")
                        .hasRole("SELLER")
                        .requestMatchers("/api/v1/me/**")
                        .authenticated()
                        // Public catalog reads are added here, by the feature that brings them. Deny by default.
                        .anyRequest()
                        .denyAll())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.decoder(jwtDecoder).jwtAuthenticationConverter(new AccessTokenConverter()))
                        .authenticationEntryPoint(problemHandlers)
                        .accessDeniedHandler(problemHandlers))
                .exceptionHandling(exceptions ->
                        exceptions.authenticationEntryPoint(problemHandlers).accessDeniedHandler(problemHandlers));
        return http.build();
    }

    /**
     * No chain keeps a session or authenticates by cookie: the API takes a bearer token from the Authorization header,
     * which a browser never attaches by itself, so there is no ambient credential for a cross-site request to ride on.
     * CSRF protection would only reject legitimate token calls. Revisit this for the chain that serves the refresh
     * cookie (security.md#refresh-token), which needs its own CSRF handling.
     */
    private static HttpSecurity stateless(HttpSecurity http) {
        return http.csrf(AbstractHttpConfigurer::disable) // NOSONAR: stateless bearer-token API, see above
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
    }

    @Bean
    JwtDecoder jwtDecoder(JwtProperties properties, ResourceLoader resourceLoader, Clock clock) {
        Map<String, RSAPublicKey> keys = PublicKeys.parse(properties.publicKeys(), resourceLoader);
        if (keys.isEmpty()) {
            throw new IllegalStateException(
                    "No JWT public key is configured. Set marketplace.security.jwt.public-keys.<kid> to an X.509 PEM.");
        }
        return new KidJwtDecoder(keys, properties.issuer(), clock);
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
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(CORS_MAX_AGE);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
