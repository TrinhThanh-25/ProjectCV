package com.example.demo.user.dto.request;

import com.example.demo.user.enums.Gender;
import java.time.LocalDateTime;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserRequest {
    private String displayName;
    private String username;
    private String email;
    private String phoneNumber;
    private Gender gender;
    private LocalDateTime dateOfBirth;
}
