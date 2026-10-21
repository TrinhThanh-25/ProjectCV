package com.example.demo.user.dto.request;

import com.example.demo.user.enums.Gender;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserRequest {

    @Size(max = 255)
    private String displayName;

    @Size(min = 3, max = 255)
    @NotBlank
    private String username;

    @Email
    @Size(max = 255)
    @NotBlank
    private String email;

    @Size(max = 30)
    private String phoneNumber;

    private Gender gender;

    @PastOrPresent
    private LocalDateTime dateOfBirth;
}
