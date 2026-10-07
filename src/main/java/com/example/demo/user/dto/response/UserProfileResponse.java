package com.example.demo.user.dto.response;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserProfileResponse {
    private String username;
    private String profileImageUrl;
    private Long followingCount;
    private Long followerCount;
    private Double rating;
    private LocalDateTime joinedAt;
}
