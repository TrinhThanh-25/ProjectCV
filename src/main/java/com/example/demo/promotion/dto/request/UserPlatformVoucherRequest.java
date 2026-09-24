package com.example.demo.promotion.dto.request;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserPlatformVoucherRequest {
    private Integer quantity;
    private Long platformVoucherId;
}
