package com.example.demo.user.service;

import com.example.demo.user.converter.AddressConverter;
import com.example.demo.user.converter.RoleConverter;
import com.example.demo.user.converter.UserConverter;
import com.example.demo.user.dto.request.AddressRequest;
import com.example.demo.user.dto.request.UserRequest;
import com.example.demo.user.dto.response.AddressResponse;
import com.example.demo.user.dto.response.RoleResponse;
import com.example.demo.user.dto.response.UserResponse;
import com.example.demo.user.entity.Address;
import com.example.demo.user.entity.User;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.user.repository.AddressRepository;
import com.example.demo.user.repository.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.example.demo.user.repository.RoleRepository;
import com.example.demo.user.entity.Role;
import com.example.demo.cart.repository.CartRepository;
import com.example.demo.cart.entity.Cart;

@Service
public class UserServiceImpl implements UserService {
    private final UserRepository userRepository;
    private final AddressRepository addressRepository;
    private final CartRepository cartRepository;
    private final RoleRepository roleRepository;
    private final UserConverter userConverter;
    private final AddressConverter addressConverter;
    private final RoleConverter roleConverter;

    public UserServiceImpl(
            UserRepository userRepository,
            AddressRepository addressRepository,
            CartRepository cartRepository,
            UserConverter userConverter,
            AddressConverter addressConverter,
            RoleRepository roleRepository,
            RoleConverter roleConverter) {
        this.userRepository = userRepository;
        this.addressRepository = addressRepository;
        this.cartRepository = cartRepository;
        this.userConverter = userConverter;
        this.addressConverter = addressConverter;
        this.roleRepository = roleRepository;
        this.roleConverter = roleConverter;
    }

    @Override
    @Transactional
    public UserResponse createUser(UserRequest userRequest) {
        User user = userConverter.toEntity(userRequest);
        user = userRepository.save(user);
        if(user.getCart() == null) {
            Cart cart = new Cart();
            cart.setUser(user);
            cartRepository.save(cart);
        }
        return userConverter.toResponse(user);
    }

    @Override
    public UserResponse getUserById(Long userId) {
        User user = getUser(userId);
        return userConverter.toResponse(user);
    }

    @Override
    @Transactional
    public UserResponse updateUser(Long userId, UserRequest userRequest) {
        User existingUser = getUser(userId);
        userConverter.updateEntity(userRequest, existingUser);
        User updatedUser = userRepository.save(existingUser);
        return userConverter.toResponse(updatedUser);
    }

    @Override
    @Transactional
    public void deleteUser(Long userId) {
        User existingUser = getUser(userId);
        userRepository.delete(existingUser);
    }

    @Override
    public List<RoleResponse> getUserRoles(Long userId) {
        getUser(userId);
        List<Role> roles = roleRepository.findByUsersId(userId);
        return roleConverter.toResponseList(roles);
    }

    @Override
    @Transactional
    public AddressResponse createAddress(Long userId, AddressRequest addressRequest) {
        User user = getUser(userId);
        Address address = addressConverter.toEntity(addressRequest);
        address.setUser(user);
        Address savedAddress = addressRepository.save(address);
        return addressConverter.toResponse(savedAddress);
    }

    @Override
    public List<AddressResponse> getAddresses(Long userId) {
        getUser(userId);
        List<Address> addresses = addressRepository.findByUserId(userId);
        return addresses.stream().map(addressConverter::toResponse).toList();
    }

    @Override
    public AddressResponse getAddressById(Long userId, Long addressId) {
        getUser(userId);
        Address address = addressRepository.findByUserIdAndId(userId, addressId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found"));
        return addressConverter.toResponse(address);
    }

    @Override
    @Transactional
    public AddressResponse updateAddress(Long userId, Long addressId, AddressRequest addressRequest) {
        getUser(userId);
        Address address = addressRepository.findByUserIdAndId(userId, addressId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found"));
        addressConverter.updateEntity(addressRequest, address);
        address = addressRepository.save(address);
        return addressConverter.toResponse(address);
    }

    @Override
    @Transactional
    public void deleteAddress(Long userId, Long addressId) {
        getUser(userId);
        Address address = addressRepository.findByUserIdAndId(userId, addressId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found"));
        addressRepository.delete(address);
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
