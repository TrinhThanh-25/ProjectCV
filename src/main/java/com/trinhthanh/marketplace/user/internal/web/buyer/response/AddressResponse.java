package com.trinhthanh.marketplace.user.internal.web.buyer.response;

import com.trinhthanh.marketplace.user.internal.service.AddressView;
import java.util.UUID;

/** An Address as its owner sees it. It carries no User ID and no timestamps. */
public record AddressResponse(UUID id, String recipientName, String phone, String line, boolean isDefault) {

    public static AddressResponse from(AddressView view) {
        return new AddressResponse(view.id(), view.recipientName(), view.phone(), view.line(), view.isDefault());
    }
}
