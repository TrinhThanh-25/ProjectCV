package com.example.demo.user.converter;

import com.example.demo.user.dto.request.UserRequest;
import com.example.demo.user.dto.response.UserResponse;
import com.example.demo.user.entity.User;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class UserConverter {

    public User toEntity(UserRequest userRequest) {
        User user = new User();
        user.setDisplayName(userRequest.getDisplayName());
        user.setEmail(userRequest.getEmail());
        user.setPhoneNumber(userRequest.getPhoneNumber());
        user.setGender(userRequest.getGender());
        return user;
    }

    public UserResponse toResponse(User user) {
        UserResponse userResponse = new UserResponse();
        userResponse.setId(user.getId());
        userResponse.setDisplayName(user.getDisplayName());
        userResponse.setEmail(user.getEmail());
        userResponse.setPhoneNumber(user.getPhoneNumber());
        userResponse.setAccountStatus(user.getAccountStatus());
        userResponse.setGender(user.getGender());
        return userResponse;
    }

    public List<UserResponse> toResponseList(List<User> entities) {
        return entities.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            UserRequest userRequest,
            User user
    ) {
        user.setDisplayName(userRequest.getDisplayName());
        user.setEmail(userRequest.getEmail());
        user.setPhoneNumber(userRequest.getPhoneNumber());
        user.setGender(userRequest.getGender());
    }
}
