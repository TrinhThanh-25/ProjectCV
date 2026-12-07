package com.trinhthanh.marketplace.identity.internal.web.buyer;

import com.trinhthanh.marketplace.identity.internal.service.address.AddressView;
import java.util.UUID;

/** An Address as its owner sees it. It carries no User ID and no timestamps. */
public record AddressResponse(UUID id, String recipientName, String phone, String line, boolean isDefault) {

    public static AddressResponse from(AddressView view) {
        return new AddressResponse(view.id(), view.recipientName(), view.phone(), view.line(), view.isDefault());
    }
}
