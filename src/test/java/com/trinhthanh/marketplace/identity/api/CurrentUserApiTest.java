package com.trinhthanh.marketplace.identity.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CurrentUserApiTest {

    @Test
    @DisplayName("Role names are the API's UPPER_SNAKE strings")
    void roleNames() {
        // then
        assertThat(Role.values()).extracting(Enum::name).containsExactly("BUYER", "SELLER", "ADMIN");
    }
}
