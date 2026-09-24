package com.example.demo.engagement.dto.response;

import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Getter
@Setter
public class UserShopFollowResponse {
    private Long id;
    private LocalDateTime followedAt;
    private Long userId;
    private Long shopId;
}
