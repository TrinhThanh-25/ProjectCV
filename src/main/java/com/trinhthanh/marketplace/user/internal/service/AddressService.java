package com.trinhthanh.marketplace.user.internal.service;

import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.id.AddressId;
import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.user.UserErrorCode;
import com.trinhthanh.marketplace.user.internal.entity.Address;
import com.trinhthanh.marketplace.user.internal.mapper.AddressMapper;
import com.trinhthanh.marketplace.user.internal.mapper.AddressView;
import com.trinhthanh.marketplace.user.internal.repository.AddressRepository;
import com.trinhthanh.marketplace.user.internal.repository.UserRepository;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Changes to a User's Addresses. Every write locks the owning User's row first, which keeps the cap and the single
 * Default address correct under concurrency. Nothing here logs a field of an Address
 * (security.md#sensitive-data-in-logs).
 */
@Service
public class AddressService {

    /** The most Addresses one User keeps. */
    static final int MAX_ADDRESSES = 10;

    private final AddressRepository addresses;
    private final UserRepository users;
    private final AddressMapper mapper;

    public AddressService(AddressRepository addresses, UserRepository users, AddressMapper mapper) {
        this.addresses = addresses;
        this.users = users;
        this.mapper = mapper;
    }

    /**
     * Saves an Address, up to {@value #MAX_ADDRESSES} per User. The User's first Address becomes the Default address,
     * and so does a later one saved with {@code makeDefault}.
     */
    @Transactional
    public AddressView create(UserId userId, AddressDetails details, boolean makeDefault) {
        users.lockById(userId.value());
        long saved = addresses.countByUserId(userId.value());
        if (saved >= MAX_ADDRESSES) {
            throw new DomainException(
                    UserErrorCode.USER_ADDRESS_LIMIT_REACHED,
                    "You already have %d addresses. Delete one before saving another.".formatted(MAX_ADDRESSES));
        }
        boolean asDefault = saved == 0 || makeDefault;
        if (asDefault && saved > 0) {
            clearDefault(userId);
        }
        Address created = addresses.save(
                Address.create(userId.value(), details.recipientName(), details.phone(), details.line(), asDefault));
        flushOrConflict();
        return mapper.toView(created);
    }

    /**
     * Makes an Address the Default address. Doing it to the current default changes nothing.
     *
     * @return false when it is unknown or another User's
     */
    @Transactional
    public boolean makeDefault(UserId userId, AddressId addressId) {
        users.lockById(userId.value());
        Optional<Address> found = addresses.findByIdAndUserId(addressId.value(), userId.value());
        if (found.isEmpty()) {
            return false;
        }
        if (!found.get().isDefault()) {
            clearDefault(userId);
            found.get().makeDefault();
            flushOrConflict();
        }
        return true;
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
            return mapper.toView(address);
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
        boolean wasDefault = found.get().isDefault();
        addresses.delete(found.get());
        // The old default must be gone before the new one is set, or the one-default index would refuse it.
        addresses.flush();
        if (wasDefault) {
            addresses.findNewestOf(userId.value()).ifPresent(Address::makeDefault);
            flushOrConflict();
        }
        return true;
    }

    /** Takes the role from the current default, flushing so the one-default index never sees two. */
    private void clearDefault(UserId userId) {
        addresses.findByUserIdAndIsDefaultTrue(userId.value()).ifPresent(Address::clearDefault);
        flushOrConflict();
    }

    /**
     * Flushes the pending Address writes. The one-default index is the backstop behind the User-row lock, so a
     * violation means a writer that skipped the lock won a race: it is answered as a conflict, not a 500. The
     * exception is not logged, because the database's message names the User's ID.
     */
    private void flushOrConflict() {
        try {
            addresses.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new DomainException(UserErrorCode.USER_ADDRESS_DEFAULT_CONFLICT);
        }
    }
}
