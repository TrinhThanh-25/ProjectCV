package com.trinhthanh.marketplace.identity.internal.service.address;

import com.trinhthanh.marketplace.identity.internal.entity.Address;
import java.util.UUID;

/** One Address as the services hand it to the web layer. */
public record AddressView(UUID id, String recipientName, String phone, String line, boolean isDefault) {

    /** Copies what a caller may see of an Address. */
    static AddressView from(Address address) {
        return new AddressView(
                address.getId(),
                address.getRecipientName(),
                address.getPhone(),
                address.getLine(),
                address.isDefault());
    }
}
