package com.trinhthanh.marketplace.architecture;

import com.trinhthanh.marketplace.MarketplaceApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

class ModularityTest {

    @Test
    @DisplayName("Application modules respect their boundaries and form an acyclic graph")
    void verifiesModuleStructure() {
        // given
        ApplicationModules modules = ApplicationModules.of(MarketplaceApplication.class);

        // when / then
        modules.verify();
    }
}
