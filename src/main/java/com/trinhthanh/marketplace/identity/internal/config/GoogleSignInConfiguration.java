package com.trinhthanh.marketplace.identity.internal.config;

import com.trinhthanh.marketplace.identity.internal.config.properties.GoogleProperties;
import com.trinhthanh.marketplace.identity.internal.integration.GoogleIdTokenVerifier;
import com.trinhthanh.marketplace.identity.internal.integration.JwksGoogleIdTokenVerifier;
import com.trinhthanh.marketplace.identity.internal.service.google.GoogleClientIds;
import java.util.Set;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Wires the Google ID-token check: Google's key source and the allowlist of our client IDs. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(GoogleProperties.class)
class GoogleSignInConfiguration {

    @Bean
    GoogleIdTokenVerifier googleIdTokenVerifier(GoogleProperties properties) {
        return new JwksGoogleIdTokenVerifier(
                properties.jwksUri(), properties.connectTimeout(), properties.readTimeout());
    }

    @Bean
    GoogleClientIds googleClientIds(GoogleProperties properties) {
        return new GoogleClientIds(Set.copyOf(properties.clientIds()));
    }
}
