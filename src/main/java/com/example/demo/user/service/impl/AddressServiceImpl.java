package com.example.demo.user.service.impl;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.user.converter.AddressConverter;
import com.example.demo.user.dto.request.AddressRequest;
import com.example.demo.user.dto.response.AddressResponse;
import com.example.demo.user.entity.Address;
import com.example.demo.user.entity.User;
import com.example.demo.user.repository.AddressRepository;
import com.example.demo.user.service.AddressService;
import com.example.demo.user.service.UserService;
import com.example.demo.user.validator.AddressValidator;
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
    private final AddressValidator addressValidator;

    @Override
    @Transactional
    public AddressResponse createAddress(Long userId, AddressRequest addressRequest) {
        User user = userService.getUserEntityForUpdate(userId);
        boolean makeDefault = Boolean.TRUE.equals(addressRequest.getIsDefault())
            || !addressRepository.existsByUserId(userId);
        clearOtherDefaultAddresses(userId, null, makeDefault);
        Address address = addressConverter.toEntity(addressRequest);
        address.setIsDefault(makeDefault);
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
        addressValidator.validateDefaultChange(address, addressRequest.getIsDefault());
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
        if (Boolean.TRUE.equals(address.getIsDefault())) {
            addressRepository.findFirstByUserIdAndIdNotOrderByIdDesc(userId, addressId)
                .ifPresent(replacement -> replacement.setIsDefault(true));
        }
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
