package com.trinhthanh.marketplace.platform.internal.security;

import com.trinhthanh.marketplace.platform.api.SecurityChainApi;
import com.trinhthanh.marketplace.platform.internal.config.properties.HttpLimitsProperties;
import com.trinhthanh.marketplace.platform.internal.error.ProblemResponseWriter;
import com.trinhthanh.marketplace.platform.internal.idempotency.IdempotencyBodyFilter;
import java.time.Duration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.oauth2.server.resource.OAuth2ResourceServerConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

/** What every API filter chain has in common (security.md#transport-and-exposure), shared with module chains. */
@Component
public final class StatelessApiSecurity implements SecurityChainApi {

    private static final String CONTENT_SECURITY_POLICY = "default-src 'none'; frame-ancestors 'none'";
    private static final Duration HSTS_MAX_AGE = Duration.ofDays(365);

    private final JwtDecoder jwtDecoder;
    private final Converter<Jwt, AbstractAuthenticationToken> accessTokenConverter;
    private final ProblemSecurityHandlers problemHandlers;
    private final ProblemResponseWriter problemWriter;
    private final HttpLimitsProperties limits;
    private final CorsConfigurationSource corsConfigurationSource;

    public StatelessApiSecurity(
            JwtDecoder jwtDecoder,
            Converter<Jwt, AbstractAuthenticationToken> accessTokenConverter,
            ProblemSecurityHandlers problemHandlers,
            ProblemResponseWriter problemWriter,
            HttpLimitsProperties limits,
            CorsConfigurationSource corsConfigurationSource) {
        this.jwtDecoder = jwtDecoder;
        this.accessTokenConverter = accessTokenConverter;
        this.problemHandlers = problemHandlers;
        this.problemWriter = problemWriter;
        this.limits = limits;
        this.corsConfigurationSource = corsConfigurationSource;
    }

    /**
     * No chain keeps a session or authenticates by a cookie that a cross-site request could ride on: the API takes a
     * bearer token from the Authorization header, which a browser never attaches by itself, so CSRF protection would
     * only reject legitimate token calls. The one cookie, the refresh token, is {@code SameSite=Strict} and only sent
     * to the refresh endpoint, whose response a cross-site page cannot read (see the {@code identity} module's chain).
     */
    public static HttpSecurity stateless(HttpSecurity http) {
        return http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
    }

    @Override
    public HttpSecurity common(HttpSecurity http) throws Exception {
        return stateless(http)
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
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
                .addFilterAfter(new IdempotencyBodyFilter(problemWriter), RequestSizeLimitFilter.class)
                .exceptionHandling(exceptions ->
                        exceptions.authenticationEntryPoint(problemHandlers).accessDeniedHandler(problemHandlers));
    }

    @Override
    public Customizer<OAuth2ResourceServerConfigurer<HttpSecurity>> bearerToken() {
        return resourceServer -> resourceServer
                .jwt(jwt -> jwt.decoder(jwtDecoder).jwtAuthenticationConverter(accessTokenConverter))
                .authenticationEntryPoint(problemHandlers)
                .accessDeniedHandler(problemHandlers);
    }
}
