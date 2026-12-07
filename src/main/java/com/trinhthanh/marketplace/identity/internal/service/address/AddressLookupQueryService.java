package com.trinhthanh.marketplace.identity.internal.service.address;

import com.trinhthanh.marketplace.identity.AddressApi;
import com.trinhthanh.marketplace.identity.AddressCopy;
import com.trinhthanh.marketplace.identity.internal.repository.AddressRepository;
import com.trinhthanh.marketplace.shared.id.AddressId;
import com.trinhthanh.marketplace.shared.id.UserId;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Answers other modules' questions about a User's Addresses ({@link AddressApi}). Not merged into
 * {@link AddressQueryService}: both have a {@code find(UserId, AddressId)}, with different results.
 */
@Service
@Transactional(readOnly = true)
public class AddressLookupQueryService implements AddressApi {

    private final AddressRepository addresses;

    public AddressLookupQueryService(AddressRepository addresses) {
        this.addresses = addresses;
    }

    @Override
    public Optional<AddressCopy> find(UserId userId, AddressId addressId) {
        return addresses
                .findByIdAndUserId(addressId.value(), userId.value())
                .map(address -> new AddressCopy(address.getRecipientName(), address.getPhone(), address.getLine()));
    }
}
