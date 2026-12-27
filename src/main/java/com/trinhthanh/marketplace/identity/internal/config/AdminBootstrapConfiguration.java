package com.trinhthanh.marketplace.identity.internal.config;

import com.trinhthanh.marketplace.identity.internal.config.properties.AdminBootstrapProperties;
import com.trinhthanh.marketplace.identity.internal.service.admin.AdminEmails;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Wires the configured Admin emails. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AdminBootstrapProperties.class)
class AdminBootstrapConfiguration {

    @Bean
    AdminEmails adminEmails(AdminBootstrapProperties properties) {
        return AdminEmails.of(properties.bootstrapEmails());
    }
}
