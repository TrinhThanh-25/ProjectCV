package com.trinhthanh.marketplace.identity.internal.service.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Objects;
import java.util.Properties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

class AuthRateLimitTest {

    private static final Properties CONFIG = load();

    private static Properties load() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        return Objects.requireNonNull(yaml.getObject(), "application.yml did not load");
    }

    @ParameterizedTest
    @EnumSource(AuthRateLimit.class)
    @DisplayName("Every auth rate limit is configured in application.yml, so a misspelt name cannot reach production")
    void isConfigured(AuthRateLimit limit) {
        // given
        String prefix = "marketplace.rate-limit.limits." + limit.configName() + ".";

        // when / then
        assertThat(CONFIG.getProperty(prefix + "requests")).isNotBlank();
        assertThat(CONFIG.getProperty(prefix + "per")).isNotBlank();
    }
}
