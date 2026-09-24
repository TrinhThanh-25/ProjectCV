package com.example.demo.user.dto.request;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AddressRequest {
    private String recipientName;
    private String recipientPhone;
    private String addressText;
    private Boolean isDefault;
}
