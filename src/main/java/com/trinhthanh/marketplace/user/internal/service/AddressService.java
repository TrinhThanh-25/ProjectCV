package com.trinhthanh.marketplace.user.internal.service;

import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.user.internal.entity.Address;
import com.trinhthanh.marketplace.user.internal.repository.AddressRepository;
import com.trinhthanh.marketplace.user.internal.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Changes to a User's Addresses. Nothing here logs a field of an Address (security.md#sensitive-data-in-logs). */
@Service
public class AddressService {

    private final AddressRepository addresses;
    private final UserRepository users;

    public AddressService(AddressRepository addresses, UserRepository users) {
        this.addresses = addresses;
        this.users = users;
    }

    /** Saves an Address. The User's first Address becomes the Default address. */
    @Transactional
    public AddressView create(UserId userId, String recipientName, String phone, String line) {
        // Serialise this User's address writes, so two first creates cannot both become the default.
        users.lockById(userId.value());
        boolean first = !addresses.existsByUserId(userId.value());
        Address saved = addresses.save(Address.create(userId.value(), recipientName, phone, line, first));
        return AddressQueryService.view(saved);
    }
}
