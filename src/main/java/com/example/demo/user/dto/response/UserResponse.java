package com.example.demo.user.dto.response;

import com.example.demo.user.enums.AccountStatus;
import com.example.demo.user.enums.Gender;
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
