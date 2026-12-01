package com.trinhthanh.marketplace.user.internal.service.address;

import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.user.internal.entity.Address;
import com.trinhthanh.marketplace.user.internal.repository.AddressRepository;
import com.trinhthanh.marketplace.user.internal.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Changes to a User's Addresses. Every write locks the owning User's row first, which keeps the cap and the single
 * Default address correct under concurrency. Nothing here logs a field of an Address
 * (security.md#logs).
 */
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
    public AddressView create(UserId userId, AddressDetails details) {
        users.lockById(userId.value());
        long saved = addresses.countByUserId(userId.value());
        boolean asDefault = saved == 0;
        Address created = addresses.save(
                Address.create(userId.value(), details.recipientName(), details.phone(), details.line(), asDefault));
        return AddressView.from(created);
    }
}
