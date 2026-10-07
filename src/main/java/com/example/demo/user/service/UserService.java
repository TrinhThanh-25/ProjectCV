package com.example.demo.user.service;

import com.example.demo.user.dto.request.UserRequest;
import com.example.demo.user.dto.request.AddressRequest;
import com.example.demo.user.dto.response.AddressResponse;
import com.example.demo.user.dto.response.RoleResponse;
import com.example.demo.user.dto.response.UserResponse;
import com.example.demo.user.dto.response.UserProfileResponse;
import java.util.List;

public interface UserService {
    UserResponse getUser(Long userId);

    UserProfileResponse getUserProfile(Long userId);

    UserResponse updateUser(Long userId, UserRequest userRequest);

    void deleteUser(Long userId);

    List<RoleResponse> getUserRoles(Long userId);

    AddressResponse createAddress(Long userId, AddressRequest addressRequest);

    List<AddressResponse> getAddresses(Long userId);

    AddressResponse getAddress(Long userId, Long addressId);

    AddressResponse updateAddress(Long userId, Long addressId, AddressRequest addressRequest);

    void deleteAddress(Long userId, Long addressId);
}
