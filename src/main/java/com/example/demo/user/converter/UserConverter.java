package com.example.demo.user.converter;

import com.example.demo.user.dto.request.UserRequest;
import com.example.demo.user.dto.response.UserProfileResponse;
import com.example.demo.user.dto.response.UserResponse;
import com.example.demo.user.dto.response.UserSummaryResponse;
import com.example.demo.user.entity.User;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class UserConverter {

    public User toEntity(UserRequest userRequest) {
        return User.builder()
            .displayName(userRequest.getDisplayName())
            .username(userRequest.getUsername())
            .email(userRequest.getEmail())
            .phoneNumber(userRequest.getPhoneNumber())
            .gender(userRequest.getGender())
            .dateOfBirth(userRequest.getDateOfBirth())
            .build();
    }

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
            .profileImageUrl(user.getProfileImageUrl())
            .build();
    }

    public List<UserResponse> toResponseList(List<User> users) {
        return users.stream().map(this::toResponse).toList();
    }

    public UserSummaryResponse toSummaryResponse(User user) {
        UserSummaryResponse response = new UserSummaryResponse();
        response.setId(user.getId());
        response.setUsername(user.getUsername());
        response.setDisplayName(user.getDisplayName());
        response.setProfileImageUrl(user.getProfileImageUrl());
        return response;
    }

    public List<UserSummaryResponse> toSummaryResponseList(List<User> users) {
        return users.stream().map(this::toSummaryResponse).toList();
    }

    public UserProfileResponse toProfileResponse(
        User user,
        Long followingCount,
        Long followerCount,
        Double rating
    ) {
        return UserProfileResponse.builder()
            .username(user.getUsername())
            .profileImageUrl(user.getProfileImageUrl())
            .followingCount(followingCount)
            .followerCount(followerCount)
            .rating(rating)
            .joinedAt(user.getJoinedAt())
            .build();
    }

    public void updateEntity(UserRequest userRequest, User user) {
        user.setDisplayName(userRequest.getDisplayName());
        if (userRequest.getUsername() != null) {
            user.setUsername(userRequest.getUsername());
        }
        user.setEmail(userRequest.getEmail());
        user.setPhoneNumber(userRequest.getPhoneNumber());
        user.setGender(userRequest.getGender());
        user.setDateOfBirth(userRequest.getDateOfBirth());
    }
}
