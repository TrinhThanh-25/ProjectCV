package com.trinhthanh.marketplace.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PostgresImagePinTest {

    @Test
    @DisplayName("Testcontainers and local Compose use the same pinned PostgreSQL image")
    void composeAndTestcontainersPinTheSameImage() throws IOException {
        // given
        String compose = Files.readString(Path.of("compose.yaml"));

        // when / then: Dependabot bumps compose.yaml; this test makes the Testcontainers pin follow
        assertThat(compose).contains("image: " + PostgresTestcontainer.IMAGE);
    }
}
