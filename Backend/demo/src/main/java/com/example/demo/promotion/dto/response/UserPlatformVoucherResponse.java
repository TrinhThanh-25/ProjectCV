package com.example.demo.promotion.dto.response;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserPlatformVoucherResponse {
    private Long id;
    private Integer quantity;
    private Long userId;
    private Long platformVoucherId;
}
