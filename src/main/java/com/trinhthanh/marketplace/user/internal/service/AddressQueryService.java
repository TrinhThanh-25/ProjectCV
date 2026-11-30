package com.trinhthanh.marketplace.user.internal.service;

import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.user.internal.entity.Address;
import com.trinhthanh.marketplace.user.internal.repository.AddressRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads of a User's Addresses. */
@Service
@Transactional(readOnly = true)
public class AddressQueryService {

    private final AddressRepository addresses;

    public AddressQueryService(AddressRepository addresses) {
        this.addresses = addresses;
    }

    /** The caller's Addresses: the Default address first, then the newest created. At most 10, so unpaged. */
    public List<AddressView> list(UserId userId) {
        return addresses.findAllOf(userId.value()).stream()
                .map(AddressQueryService::view)
                .toList();
    }

    /** One of the caller's Addresses, empty when it is unknown or another User's. */
    public Optional<AddressView> find(UserId userId, UUID addressId) {
        return addresses.findByIdAndUserId(addressId, userId.value()).map(AddressQueryService::view);
    }

    static AddressView view(Address address) {
        return new AddressView(
                address.getId(),
                address.getRecipientName(),
                address.getPhone(),
                address.getLine(),
                address.isDefault());
    }
}
