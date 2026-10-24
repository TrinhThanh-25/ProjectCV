package com.example.demo.user.converter;

import com.example.demo.user.dto.request.UserRequest;
import com.example.demo.user.dto.response.UserProfileResponse;
import com.example.demo.user.dto.response.UserResponse;
import com.example.demo.user.dto.response.UserSummaryResponse;
import com.example.demo.user.entity.User;
import org.springframework.stereotype.Component;

@Component
public class UserConverter {

    public UserResponse toResponse(User user) {
        return UserResponse.builder()
            .id(user.getId())
            .displayName(user.getDisplayName())
            .username(user.getUsername())
            .email(user.getEmail())
            .phoneNumber(user.getPhoneNumber())
            .accountStatus(user.getAccountStatus())
            .gender(user.getGender())
            .dateOfBirth(user.getDateOfBirth())
            .profileImageId(user.getProfileImage() == null ? null : user.getProfileImage().getId())
            .build();
    }

    public UserSummaryResponse toSummaryResponse(User user) {
        UserSummaryResponse response = new UserSummaryResponse();
        response.setId(user.getId());
        response.setUsername(user.getUsername());
        response.setDisplayName(user.getDisplayName());
        response.setProfileImageId(user.getProfileImage() == null ? null : user.getProfileImage().getId());
        return response;
    }

    public UserProfileResponse toProfileResponse(
        User user,
        Long followingCount,
        Long followerCount,
        Double rating
    ) {
        return UserProfileResponse.builder()
            .username(user.getUsername())
            .profileImageId(user.getProfileImage() == null ? null : user.getProfileImage().getId())
            .followingCount(followingCount)
            .followerCount(followerCount)
            .rating(rating)
            .joinedAt(user.getJoinedAt())
            .build();
    }

    public void updateEntity(UserRequest userRequest, User user) {
        if (userRequest.getDisplayName() != null) {
            user.setDisplayName(userRequest.getDisplayName());
        }
        if (userRequest.getUsername() != null) {
            user.setUsername(userRequest.getUsername());
        }
        if (userRequest.getEmail() != null) {
            user.setEmail(userRequest.getEmail());
        }
        if (userRequest.getPhoneNumber() != null) {
            user.setPhoneNumber(userRequest.getPhoneNumber());
        }
        if (userRequest.getGender() != null) {
            user.setGender(userRequest.getGender());
        }
        if (userRequest.getDateOfBirth() != null) {
            user.setDateOfBirth(userRequest.getDateOfBirth());
        }
    }
}
