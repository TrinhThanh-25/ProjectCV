package com.trinhthanh.marketplace.media.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Objects;
import java.util.Properties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

class SlotRateLimitConfigTest {

    private static final Properties CONFIG = load();

    private static Properties load() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        return Objects.requireNonNull(yaml.getObject(), "application.yml did not load");
    }

    @Test
    @DisplayName("The slot rate limit is configured in application.yml, so a misspelt name cannot reach production")
    void isConfigured() {
        // given
        String prefix = "marketplace.rate-limit.limits." + SlotRateLimitConfig.SLOT_LIMIT + ".";

        // when / then
        assertThat(CONFIG.getProperty(prefix + "requests")).isNotBlank();
        assertThat(CONFIG.getProperty(prefix + "per")).isNotBlank();
    }
}
