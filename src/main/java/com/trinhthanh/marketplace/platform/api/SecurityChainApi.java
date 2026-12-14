package com.trinhthanh.marketplace.platform.api;

import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.oauth2.server.resource.OAuth2ResourceServerConfigurer;

/**
 * The pieces every API filter chain shares, so a module that contributes a chain (the {@code identity} module's
 * {@code /api/v1/auth/**} chain and audience chain) gets the same headers, CORS, size limit, Problem Details and token verification as the
 * main chain, and only writes its own URL rules.
 */
public interface SecurityChainApi {

    /** Stateless, CORS, security headers, the request size limit and Problem Details for 401 and 403. */
    HttpSecurity common(HttpSecurity http) throws Exception;

    /** Verifies the {@code Authorization: Bearer} access token and turns it into the caller. */
    Customizer<OAuth2ResourceServerConfigurer<HttpSecurity>> bearerToken();
}
