package com.trinhthanh.marketplace.user.internal.service;

import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.user.UserErrorCode;
import com.trinhthanh.marketplace.user.internal.entity.Address;
import com.trinhthanh.marketplace.user.internal.repository.AddressRepository;
import com.trinhthanh.marketplace.user.internal.repository.UserRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Changes to a User's Addresses. Nothing here logs a field of an Address (security.md#sensitive-data-in-logs). */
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

    /**
     * Saves an Address, up to {@value #MAX_ADDRESSES} per User. The User's first Address becomes the Default address,
     * and so does a later one saved with {@code makeDefault}.
     */
    @Transactional
    public AddressView create(UserId userId, String recipientName, String phone, String line, boolean makeDefault) {
        // Serialise this User's address writes, so two first creates cannot both become the default.
        users.lockById(userId.value());
        long saved = addresses.countByUserId(userId.value());
        if (saved >= MAX_ADDRESSES) {
            throw new DomainException(UserErrorCode.USER_ADDRESS_LIMIT_REACHED);
        }
        boolean asDefault = saved == 0 || makeDefault;
        if (asDefault && saved > 0) {
            clearDefault(userId);
        }
        Address created = addresses.save(Address.create(userId.value(), recipientName, phone, line, asDefault));
        return AddressQueryService.view(created);
    }

    /**
     * Makes an Address the Default address. Doing it to the current default changes nothing.
     *
     * @return false when it is unknown or another User's
     */
    @Transactional
    public boolean makeDefault(UserId userId, UUID addressId) {
        users.lockById(userId.value());
        Optional<Address> found = addresses.findByIdAndUserId(addressId, userId.value());
        if (found.isEmpty()) {
            return false;
        }
        if (!found.get().isDefault()) {
            clearDefault(userId);
            found.get().makeDefault();
        }
        return true;
    }

    /** Takes the role from the current default, flushing so the one-default index never sees two. */
    private void clearDefault(UserId userId) {
        addresses.findByUserIdAndIsDefaultTrue(userId.value()).ifPresent(Address::clearDefault);
        addresses.flush();
    }

    /** Replaces an Address's fields, last write wins. Empty when it is unknown or another User's. */
    @Transactional
    public Optional<AddressView> edit(UserId userId, UUID addressId, String recipientName, String phone, String line) {
        // Serialise with this User's other address writes, so the @Version check never turns an edit into a failure.
        users.lockById(userId.value());
        return addresses.findByIdAndUserId(addressId, userId.value()).map(address -> {
            address.replaceDetails(recipientName, phone, line);
            return AddressQueryService.view(address);
        });
    }

    /**
     * Deletes an Address. Deleting the Default address passes the role to the newest remaining one.
     *
     * @return false when it is unknown or another User's
     */
    @Transactional
    public boolean delete(UserId userId, UUID addressId) {
        users.lockById(userId.value());
        Optional<Address> found = addresses.findByIdAndUserId(addressId, userId.value());
        if (found.isEmpty()) {
            return false;
        }
        boolean wasDefault = found.get().isDefault();
        addresses.delete(found.get());
        // The old default must be gone before the new one is set, or the one-default index would refuse it.
        addresses.flush();
        if (wasDefault) {
            addresses
                    .findFirstByUserIdOrderByCreatedAtDescIdDesc(userId.value())
                    .ifPresent(Address::makeDefault);
        }
        return true;
    }
}
