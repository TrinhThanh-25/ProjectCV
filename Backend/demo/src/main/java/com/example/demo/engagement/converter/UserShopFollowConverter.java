package com.example.demo.engagement.converter;

import com.example.demo.engagement.dto.request.UserShopFollowRequest;
import com.example.demo.engagement.dto.response.UserShopFollowResponse;
import com.example.demo.engagement.entity.UserShopFollow;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class UserShopFollowConverter {

    public UserShopFollow toEntity(UserShopFollowRequest userShopFollowRequest) {
        UserShopFollow userShopFollow = new UserShopFollow();
        userShopFollow.setFollowedAt(userShopFollowRequest.getFollowedAt());
        return userShopFollow;
    }

    public UserShopFollowResponse toResponse(UserShopFollow userShopFollow) {
        UserShopFollowResponse userShopFollowResponse = new UserShopFollowResponse();
        userShopFollowResponse.setId(userShopFollow.getId());
        userShopFollowResponse.setFollowedAt(userShopFollow.getFollowedAt());
        userShopFollowResponse.setUserId(
            userShopFollow.getUser() == null ? null : userShopFollow.getUser().getId()
        );
        userShopFollowResponse.setShopId(
            userShopFollow.getShop() == null ? null : userShopFollow.getShop().getId()
        );
        return userShopFollowResponse;
    }

    public List<UserShopFollowResponse> toResponseList(List<UserShopFollow> entities) {
        return entities.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            UserShopFollowRequest userShopFollowRequest,
            UserShopFollow userShopFollow
    ) {
        userShopFollow.setFollowedAt(userShopFollowRequest.getFollowedAt());
    }
}
