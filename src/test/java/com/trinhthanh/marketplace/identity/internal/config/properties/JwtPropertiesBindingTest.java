package com.trinhthanh.marketplace.identity.internal.config.properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.trinhthanh.marketplace.identity.internal.security.JwtKeyRing;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.core.io.DefaultResourceLoader;

class JwtPropertiesBindingTest {

    private static JwtProperties bindEnvironment(Map<String, Object> variables) {
        MutablePropertySources sources = new MutablePropertySources();
        sources.addFirst(new SystemEnvironmentPropertySource(
                StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME, variables));
        return new Binder(ConfigurationPropertySources.from(sources))
                .bind("marketplace.security.jwt", JwtProperties.class)
                .orElseGet(() -> new JwtProperties(Map.of(), Map.of(), null, null));
    }

    @Test
    @DisplayName("The variable named in .env.example binds to the kid 'local'")
    void envExampleKeyBindsToItsKid() throws IOException {
        // given the variable name as it is written in .env.example
        String name = Files.readAllLines(Path.of(".env.example")).stream()
                .filter(line -> line.startsWith("MARKETPLACE_SECURITY_JWT_"))
                .map(line -> line.substring(0, line.indexOf('=')))
                .findFirst()
                .orElseThrow();

        // when
        JwtProperties properties = bindEnvironment(Map.of(name, "file:./local-jwt-public.pem"));

        // then
        assertThat(properties.publicKeys()).containsOnlyKeys("local");
    }

    @Test
    @DisplayName("Dashes are dropped from an environment variable name, so PUBLIC_KEYS would not bind")
    void underscoreInThePropertyNameDoesNotBind() {
        // when
        JwtProperties properties = bindEnvironment(Map.of("MARKETPLACE_SECURITY_JWT_PUBLIC_KEYS_LOCAL", "x"));

        // then
        assertThat(properties.publicKeys()).isEmpty();
    }

    @Test
    @DisplayName("The application refuses to start with no signing key outside local")
    void failsWithoutKeys() {
        // given
        JwtProperties none = new JwtProperties(Map.of(), Map.of(), null, null);

        // when / then
        assertThatThrownBy(() -> JwtKeyRing.create(
                        none.publicKeys(), none.privateKeys(), none.activeKid(), false, new DefaultResourceLoader()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("private-keys");
    }

    @Test
    @DisplayName("A property source with the dashed name binds too")
    void dashedPropertyBinds() {
        // given
        MutablePropertySources sources = new MutablePropertySources();
        sources.addFirst(
                new MapPropertySource("props", Map.of("marketplace.security.jwt.public-keys.jwt-2026-11", "x")));

        // when
        JwtProperties properties = new Binder(ConfigurationPropertySources.from(sources))
                .bind("marketplace.security.jwt", JwtProperties.class)
                .get();

        // then
        assertThat(properties.publicKeys()).containsOnlyKeys("jwt-2026-11");
    }
}
