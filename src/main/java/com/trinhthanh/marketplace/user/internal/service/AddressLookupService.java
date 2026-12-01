package com.trinhthanh.marketplace.user.internal.service;

import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.user.AddressApi;
import com.trinhthanh.marketplace.user.AddressCopy;
import com.trinhthanh.marketplace.user.internal.repository.AddressRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Answers other modules' questions about a User's Addresses ({@link AddressApi}). */
@Service
@Transactional(readOnly = true)
public class AddressLookupService implements AddressApi {

    private final AddressRepository addresses;

    public AddressLookupService(AddressRepository addresses) {
        this.addresses = addresses;
    }

    @Override
    public Optional<AddressCopy> find(UserId userId, UUID addressId) {
        return addresses
                .findByIdAndUserId(addressId, userId.value())
                .map(a -> new AddressCopy(a.getRecipientName(), a.getPhone(), a.getLine()));
    }
}
