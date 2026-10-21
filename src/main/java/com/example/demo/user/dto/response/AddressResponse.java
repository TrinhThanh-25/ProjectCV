package com.example.demo.user.dto.response;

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
public class AddressResponse {

    private Long id;
    private String recipientName;
    private String recipientPhone;
    private String addressText;
    private Boolean isDefault;
    private Long userId;
}
