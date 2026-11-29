package com.trinhthanh.marketplace;

import com.trinhthanh.marketplace.shared.mapping.MarketplaceMapperConfig;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

/** Test-scope sample for the MapStruct spike, on the shared config with unmappedTargetPolicy=ERROR. */
@Mapper(config = MarketplaceMapperConfig.class, componentModel = MappingConstants.ComponentModel.DEFAULT)
interface ToolchainSampleMapper {

    Target toTarget(Source source);

    @Getter
    @RequiredArgsConstructor
    final class Source {
        private final String name;
        private final int quantity;
    }

    record Target(String name, int quantity) {}
}
