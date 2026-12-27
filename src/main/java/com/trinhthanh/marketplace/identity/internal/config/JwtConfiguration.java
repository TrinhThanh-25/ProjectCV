package com.trinhthanh.marketplace.identity.internal.config;

import com.trinhthanh.marketplace.identity.internal.config.properties.JwtProperties;
import com.trinhthanh.marketplace.identity.internal.security.AccessTokenConverter;
import com.trinhthanh.marketplace.identity.internal.security.JwtAccessTokenIssuer;
import com.trinhthanh.marketplace.identity.internal.security.JwtKeyRing;
import com.trinhthanh.marketplace.identity.internal.security.KidJwtDecoder;
import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.core.io.ResourceLoader;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

/**
 * The access token's verification side (security.md#access-token): the key ring, the decoder and the converter that
 * turns a verified token into the caller. {@code platform}'s filter chains take the decoder and the converter as
 * plain Spring beans, so they import no account type.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(JwtProperties.class)
class JwtConfiguration {

    @Bean
    JwtKeyRing jwtKeyRing(JwtProperties properties, ResourceLoader resourceLoader, Environment environment) {
        return JwtKeyRing.create(
                properties.publicKeys(),
                properties.privateKeys(),
                properties.activeKid(),
                environment.acceptsProfiles(Profiles.of("local")),
                resourceLoader);
    }

    @Bean
    JwtDecoder jwtDecoder(JwtKeyRing keys, JwtProperties properties, Clock clock, Environment environment) {
        String issuer = JwtAccessTokenIssuer.resolveIssuer(
                properties.issuer(), environment.acceptsProfiles(Profiles.of("prod")));
        return new KidJwtDecoder(keys.verificationKeys(), issuer, clock);
    }

    @Bean
    Converter<Jwt, AbstractAuthenticationToken> accessTokenConverter() {
        return new AccessTokenConverter();
    }
}
