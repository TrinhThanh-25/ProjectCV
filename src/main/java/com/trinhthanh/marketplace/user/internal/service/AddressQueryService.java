package com.trinhthanh.marketplace.user.internal.service;

import com.trinhthanh.marketplace.shared.id.AddressId;
import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.user.internal.mapper.AddressMapper;
import com.trinhthanh.marketplace.user.internal.mapper.AddressView;
import com.trinhthanh.marketplace.user.internal.repository.AddressRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads of a User's Addresses. */
@Service
@Transactional(readOnly = true)
public class AddressQueryService {

    private final AddressRepository addresses;
    private final AddressMapper mapper;

    public AddressQueryService(AddressRepository addresses, AddressMapper mapper) {
        this.addresses = addresses;
        this.mapper = mapper;
    }

    /** The caller's Addresses: the Default address first, then the newest created. At most 10, so unpaged. */
    public List<AddressView> list(UserId userId) {
        return addresses.findAllOf(userId.value()).stream().map(mapper::toView).toList();
    }

    /** One of the caller's Addresses, empty when it is unknown or another User's. */
    public Optional<AddressView> find(UserId userId, AddressId addressId) {
        return addresses.findByIdAndUserId(addressId.value(), userId.value()).map(mapper::toView);
    }
}
