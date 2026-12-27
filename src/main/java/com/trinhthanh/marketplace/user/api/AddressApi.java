package com.trinhthanh.marketplace.user.api;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.user.id.AddressId;
import java.util.Optional;

/** What checkout may ask of {@code user} about a User's Addresses, so it can copy one onto the Orders. */
public interface AddressApi {

    /**
     * One of the User's Addresses as a copy, or empty when the ID is unknown or the Address belongs to another User.
     * What an empty result means is for the caller to decide.
     */
    Optional<AddressCopy> find(UserId userId, AddressId addressId);
}
