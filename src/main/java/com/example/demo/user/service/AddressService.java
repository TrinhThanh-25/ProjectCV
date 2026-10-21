package com.example.demo.user.service;

import com.example.demo.user.dto.request.AddressRequest;
import com.example.demo.user.dto.response.AddressResponse;
import com.example.demo.user.entity.Address;
import java.util.List;

public interface AddressService {
    AddressResponse createAddress(Long userId, AddressRequest addressRequest);

    List<AddressResponse> getAddresses(Long userId);

    AddressResponse getAddress(Long userId, Long addressId);

    AddressResponse updateAddress(Long userId, Long addressId, AddressRequest addressRequest);

    void deleteAddress(Long userId, Long addressId);

    Address getAddressEntity(Long userId, Long addressId);
}
