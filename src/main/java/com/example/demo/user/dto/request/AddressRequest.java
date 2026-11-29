package com.example.demo.user.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AddressRequest {

    @NotBlank
    @Size(max = 255)
    private String recipientName;

    @NotBlank
    @Size(max = 30)
    @Pattern(regexp = "0[0-9]{9}", message = "Recipient phone must contain 10 digits starting with 0")
    private String recipientPhone;

    @NotBlank
    @Size(max = 255)
    private String addressText;

    private Boolean isDefault;
}
