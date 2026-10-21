package com.example.demo.user.service;

import com.example.demo.user.dto.request.UserRequest;
import com.example.demo.user.dto.response.RoleResponse;
import com.example.demo.user.dto.response.UserProfileResponse;
import com.example.demo.user.dto.response.UserResponse;
import com.example.demo.user.entity.User;
import java.util.List;
import java.util.Optional;

public interface UserService {
    UserResponse getUser(Long userId);

    UserResponse updateUser(Long userId, UserRequest userRequest);

    UserProfileResponse getUserProfile(Long userId);

    User getUserEntity(Long userId);

    User getUserEntity(String username);

    Optional<User> getUserByEmailEntity(String email);

    User getRegisteredSocialUserEntity(String email, String displayName, String imageUrl);

    User getRegisteredUserEntity(String username, String password);

    void changePassword(Long userId, String currentPassword, String newPassword);

    List<RoleResponse> getUserRoles(Long userId);
}
