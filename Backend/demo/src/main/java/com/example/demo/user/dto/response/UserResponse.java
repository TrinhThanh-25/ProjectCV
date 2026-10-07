package com.example.demo.user.dto.response;

import com.example.demo.user.enums.Gender;
import com.example.demo.user.enums.AccountStatus;
import java.time.LocalDateTime;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserResponse {
    private Long id;
    private String displayName;
    private String username;
    private String email;
    private String phoneNumber;
    private AccountStatus accountStatus;
    private Gender gender;
    private LocalDateTime dateOfBirth;
    private String profileImageUrl;
}
