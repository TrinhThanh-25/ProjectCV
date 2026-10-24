package com.example.demo.user.service;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.user.converter.AddressConverter;
import com.example.demo.user.dto.request.AddressRequest;
import com.example.demo.user.dto.response.AddressResponse;
import com.example.demo.user.entity.Address;
import com.example.demo.user.entity.User;
import com.example.demo.user.repository.AddressRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AddressServiceImpl implements AddressService {

    private final AddressRepository addressRepository;
    private final UserService userService;
    private final AddressConverter addressConverter;

    @Override
    @Transactional
    public AddressResponse createAddress(Long userId, AddressRequest addressRequest) {
        User user = userService.getUserEntityForUpdate(userId);
        clearOtherDefaultAddresses(userId, null, addressRequest.getIsDefault());
        Address address = addressConverter.toEntity(addressRequest);
        address.setUser(user);
        Address savedAddress = addressRepository.save(address);
        return addressConverter.toResponse(savedAddress);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AddressResponse> getAddresses(Long userId) {
        userService.getUserEntity(userId);
        List<Address> addresses = addressRepository.findByUserId(userId);
        return addressConverter.toResponseList(addresses);
    }

    @Override
    @Transactional(readOnly = true)
    public AddressResponse getAddress(Long userId, Long addressId) {
        Address address = getAddressEntity(userId, addressId);
        return addressConverter.toResponse(address);
    }

    @Override
    @Transactional
    public AddressResponse updateAddress(
        Long userId,
        Long addressId,
        AddressRequest addressRequest
    ) {
        userService.getUserEntityForUpdate(userId);
        Address address = getAddressEntity(userId, addressId);
        clearOtherDefaultAddresses(userId, addressId, addressRequest.getIsDefault());
        addressConverter.updateEntity(addressRequest, address);
        address = addressRepository.save(address);
        return addressConverter.toResponse(address);
    }

    @Override
    @Transactional
    public void deleteAddress(Long userId, Long addressId) {
        userService.getUserEntityForUpdate(userId);
        Address address = getAddressEntity(userId, addressId);
        addressRepository.delete(address);
    }

    @Override
    @Transactional(readOnly = true)
    public Address getAddressEntity(Long userId, Long addressId) {
        userService.getUserEntity(userId);
        return addressRepository
            .findByUserIdAndId(userId, addressId)
            .orElseThrow(() -> new ResourceNotFoundException("Address not found"));
    }

    private void clearOtherDefaultAddresses(
        Long userId,
        Long currentAddressId,
        Boolean makeDefault
    ) {
        if (!Boolean.TRUE.equals(makeDefault)) {
            return;
        }
        addressRepository
            .findByUserIdAndIsDefaultTrue(userId)
            .stream()
            .filter(
                address -> currentAddressId == null || !address.getId().equals(currentAddressId)
            )
            .forEach(address -> address.setIsDefault(false));
        addressRepository.flush();
    }
}
