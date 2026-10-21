package com.example.demo.user.dto.response;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserSummaryResponse {

    private Long id;
    private String username;
    private String displayName;
    private String profileImageUrl;
}
