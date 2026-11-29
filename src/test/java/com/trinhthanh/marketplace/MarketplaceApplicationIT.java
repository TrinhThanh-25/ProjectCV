package com.trinhthanh.marketplace;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

@IntegrationTest
class MarketplaceApplicationIT {

    @Test
    @DisplayName("The application context starts against PostgreSQL")
    void contextStarts(ApplicationContext context) {
        // given / when: the context is started by the test framework

        // then
        assertThat(context.getId()).isNotNull();
    }
}
