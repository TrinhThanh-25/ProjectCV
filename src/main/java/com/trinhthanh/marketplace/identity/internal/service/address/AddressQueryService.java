package com.trinhthanh.marketplace.identity.internal.service.address;

import com.trinhthanh.marketplace.identity.internal.repository.AddressRepository;
import com.trinhthanh.marketplace.shared.id.AddressId;
import com.trinhthanh.marketplace.shared.id.UserId;
import java.util.List;
import java.util.Optional;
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
                .map(AddressView::from)
                .toList();
    }

    /** One of the caller's Addresses, empty when it is unknown or another User's. */
    public Optional<AddressView> find(UserId userId, AddressId addressId) {
        return addresses.findByIdAndUserId(addressId.value(), userId.value()).map(AddressView::from);
    }
}
