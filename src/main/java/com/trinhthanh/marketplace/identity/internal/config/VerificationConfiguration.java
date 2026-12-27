package com.trinhthanh.marketplace.identity.internal.config;

import com.trinhthanh.marketplace.identity.internal.config.properties.VerificationProperties;
import com.trinhthanh.marketplace.identity.internal.service.verification.VerificationCodes;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Wires the Verification code hash with its secret. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(VerificationProperties.class)
class VerificationConfiguration {

    @Bean
    VerificationCodes verificationCodes(VerificationProperties properties) {
        return new VerificationCodes(properties.codeSecret());
    }
}
