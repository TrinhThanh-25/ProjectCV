package com.trinhthanh.marketplace.user.internal.service;

import com.trinhthanh.marketplace.shared.id.AddressId;
import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.user.AddressApi;
import com.trinhthanh.marketplace.user.AddressCopy;
import com.trinhthanh.marketplace.user.internal.mapper.AddressMapper;
import com.trinhthanh.marketplace.user.internal.repository.AddressRepository;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Answers other modules' questions about a User's Addresses ({@link AddressApi}). */
@Service
@Transactional(readOnly = true)
public class AddressLookupService implements AddressApi {

    private final AddressRepository addresses;
    private final AddressMapper mapper;

    public AddressLookupService(AddressRepository addresses, AddressMapper mapper) {
        this.addresses = addresses;
        this.mapper = mapper;
    }

    @Override
    public Optional<AddressCopy> find(UserId userId, AddressId addressId) {
        return addresses.findByIdAndUserId(addressId.value(), userId.value()).map(mapper::toCopy);
    }
}
