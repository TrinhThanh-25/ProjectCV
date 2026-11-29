package com.example.demo.user.dto.request;

import com.example.demo.user.enums.Gender;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UserRequest {

    @Size(max = 255)
    private String displayName;

    @Size(min = 3, max = 255)
    @Pattern(regexp = "(?s).*\\S.*", message = "Username cannot be blank")
    @JsonSetter(nulls = Nulls.FAIL)
    private String username;

    @Email
    @Size(max = 255)
    @Pattern(regexp = "(?s).*\\S.*", message = "Email cannot be blank")
    @JsonSetter(nulls = Nulls.FAIL)
    private String email;

    @Size(max = 30)
    private String phoneNumber;

    private Gender gender;

    @PastOrPresent
    private LocalDateTime dateOfBirth;

    @Positive
    @Setter(AccessLevel.NONE)
    private Long profileImageId;

    @JsonIgnore
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private boolean profileImagePresent;

    @JsonSetter
    public void setProfileImageId(Long profileImageId) {
        this.profileImageId = profileImageId;
        this.profileImagePresent = true;
    }

    @JsonIgnore
    public boolean hasProfileImage() {
        return profileImagePresent;
    }
}
