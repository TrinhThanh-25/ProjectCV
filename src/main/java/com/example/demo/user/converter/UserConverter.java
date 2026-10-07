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
        User user = new User();
        user.setDisplayName(userRequest.getDisplayName());
        user.setUsername(userRequest.getUsername());
        user.setEmail(userRequest.getEmail());
        user.setPhoneNumber(userRequest.getPhoneNumber());
        user.setGender(userRequest.getGender());
        user.setDateOfBirth(userRequest.getDateOfBirth());
        return user;
    }

    public UserResponse toResponse(User user) {
        UserResponse userResponse = new UserResponse();
        userResponse.setId(user.getId());
        userResponse.setDisplayName(user.getDisplayName());
        userResponse.setUsername(user.getUsername());
        userResponse.setEmail(user.getEmail());
        userResponse.setPhoneNumber(user.getPhoneNumber());
        userResponse.setAccountStatus(user.getAccountStatus());
        userResponse.setGender(user.getGender());
        userResponse.setDateOfBirth(user.getDateOfBirth());
        userResponse.setProfileImageUrl(user.getProfileImageUrl());
        return userResponse;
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
            Double rating) {
        UserProfileResponse response = new UserProfileResponse();
        response.setUsername(user.getUsername());
        response.setProfileImageUrl(user.getProfileImageUrl());
        response.setFollowingCount(followingCount);
        response.setFollowerCount(followerCount);
        response.setRating(rating);
        response.setJoinedAt(user.getJoinedAt());
        return response;
    }

    public void updateEntity(
            UserRequest userRequest,
            User user
    ) {
        user.setDisplayName(userRequest.getDisplayName());
        user.setUsername(userRequest.getUsername());
        user.setEmail(userRequest.getEmail());
        user.setPhoneNumber(userRequest.getPhoneNumber());
        user.setGender(userRequest.getGender());
        user.setDateOfBirth(userRequest.getDateOfBirth());
    }
}
