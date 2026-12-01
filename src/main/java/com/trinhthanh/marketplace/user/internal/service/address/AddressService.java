package com.trinhthanh.marketplace.user.internal.service.address;

import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.id.AddressId;
import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.user.UserErrorCode;
import com.trinhthanh.marketplace.user.internal.entity.Address;
import com.trinhthanh.marketplace.user.internal.repository.AddressRepository;
import com.trinhthanh.marketplace.user.internal.repository.UserRepository;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Changes to a User's Addresses. Every write locks the owning User's row first, which keeps the cap and the single
 * Default address correct under concurrency. Nothing here logs a field of an Address
 * (security.md#logs).
 */
@Service
public class AddressService {

    /** The most Addresses one User keeps. */
    static final int MAX_ADDRESSES = 10;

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
        if (saved >= MAX_ADDRESSES) {
            throw new DomainException(
                    UserErrorCode.USER_ADDRESS_LIMIT_REACHED,
                    "You already have %d addresses. Delete one before saving another.".formatted(MAX_ADDRESSES));
        }
        boolean asDefault = saved == 0;
        Address created = addresses.save(
                Address.create(userId.value(), details.recipientName(), details.phone(), details.line(), asDefault));
        return AddressView.from(created);
    }

    /**
     * Replaces an Address's fields, last write wins. Empty when it is unknown or another User's. It takes the User-row
     * lock too, so that it never meets a make-default on the same row and fails the {@code @Version} check.
     */
    @Transactional
    public Optional<AddressView> edit(UserId userId, AddressId addressId, AddressDetails details) {
        users.lockById(userId.value());
        return addresses.findByIdAndUserId(addressId.value(), userId.value()).map(address -> {
            address.replaceDetails(details.recipientName(), details.phone(), details.line());
            return AddressView.from(address);
        });
    }

    /**
     * Deletes an Address. Deleting the Default address passes the role to the newest remaining one.
     *
     * @return false when it is unknown or another User's
     */
    @Transactional
    public boolean delete(UserId userId, AddressId addressId) {
        users.lockById(userId.value());
        Optional<Address> found = addresses.findByIdAndUserId(addressId.value(), userId.value());
        if (found.isEmpty()) {
            return false;
        }
        addresses.delete(found.get());
        return true;
    }
}
