package com.trinhthanh.marketplace.shared.mapping;

import org.mapstruct.InjectionStrategy;
import org.mapstruct.MapperConfig;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

/**
 * The MapStruct settings every mapper uses (code-quality.md#mapping): an unmapped target field fails the
 * compile. Every {@code @Mapper} declares {@code config = MarketplaceMapperConfig.class}, which
 * ArchitectureRulesTest enforces.
 */
@MapperConfig(
        componentModel = MappingConstants.ComponentModel.SPRING,
        injectionStrategy = InjectionStrategy.CONSTRUCTOR,
        unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface MarketplaceMapperConfig {}
