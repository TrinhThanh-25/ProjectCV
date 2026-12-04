package com.trinhthanh.marketplace.user.internal.mapper;

import com.trinhthanh.marketplace.shared.mapping.MarketplaceMapperConfig;
import com.trinhthanh.marketplace.user.AddressCopy;
import com.trinhthanh.marketplace.user.internal.entity.Address;
import com.trinhthanh.marketplace.user.internal.web.buyer.AddressResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Maps an Address to what the services, the web layer and checkout see of it (code-quality.md#mapping). */
@Mapper(config = MarketplaceMapperConfig.class)
public interface AddressMapper {

    /** Lombok names the entity's getter {@code isDefault()}, which MapStruct reads as the property "default". */
    @Mapping(target = "isDefault", source = "default")
    AddressView toView(Address address);

    AddressCopy toCopy(Address address);

    AddressResponse toResponse(AddressView view);
}
