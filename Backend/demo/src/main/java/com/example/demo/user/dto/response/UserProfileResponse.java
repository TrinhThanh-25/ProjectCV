package com.example.demo.user.dto.response;

import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class UserProfileResponse {

    private String username;
    private String profileImageUrl;
    private Long followingCount;
    private Long followerCount;
    private Double rating;
    private LocalDateTime joinedAt;
}
