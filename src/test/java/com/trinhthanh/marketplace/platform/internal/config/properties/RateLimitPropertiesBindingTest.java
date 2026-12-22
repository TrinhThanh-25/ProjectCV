package com.trinhthanh.marketplace.platform.internal.config.properties;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

class RateLimitPropertiesBindingTest {

    private static RateLimitProperties bindApplicationYaml() throws IOException {
        List<PropertySource<?>> loaded =
                new YamlPropertySourceLoader().load("application", new ClassPathResource("application.yml"));
        MutablePropertySources sources = new MutablePropertySources();
        loaded.forEach(sources::addLast);
        return new Binder(ConfigurationPropertySources.from(sources))
                .bind("marketplace.rate-limit", RateLimitProperties.class)
                .get();
    }

    private static void assertLimit(RateLimitProperties properties, String name, int requests, Duration per) {
        assertThat(properties.limits().get(name)).isEqualTo(new RateLimitProperties.Limit(requests, per));
    }

    @Test
    @DisplayName("application.yml holds the auth limits of security.md, and the password reset values for step 2")
    void authLimitsComeFromConfiguration() throws IOException {
        // when
        RateLimitProperties properties = bindApplicationYaml();

        // then
        assertLimit(properties, "login-ip", 20, Duration.ofMinutes(1));
        assertLimit(properties, "login-account", 10, Duration.ofMinutes(1));
        assertLimit(properties, "register-ip", 5, Duration.ofHours(1));
        assertLimit(properties, "refresh-ip", 60, Duration.ofMinutes(1));
        assertLimit(properties, "refresh-session", 10, Duration.ofMinutes(1));
        assertLimit(properties, "password-reset-ip", 10, Duration.ofHours(1));
        assertLimit(properties, "password-reset-account", 3, Duration.ofHours(1));
    }

    @Test
    @DisplayName("Every AuthRateLimit value and image-slot-user is bound from application.yml")
    void everyNameInUseIsBound() throws IOException {
        var limits = bindApplicationYaml().limits();
        for (var name : java.util.Arrays.stream(
                        com.trinhthanh.marketplace.identity.internal.service.auth.AuthRateLimit.values())
                .map(com.trinhthanh.marketplace.identity.internal.service.auth.AuthRateLimit::configName)
                .toList()) {
            assertThat(limits).containsKey(name);
        }
        assertThat(limits).containsKey("image-slot-user");
    }
}
