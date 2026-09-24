package com.example.demo.promotion.converter;

import com.example.demo.promotion.dto.request.UserPlatformVoucherRequest;
import com.example.demo.promotion.dto.response.UserPlatformVoucherResponse;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class UserPlatformVoucherConverter {

    public UserPlatformVoucher toEntity(UserPlatformVoucherRequest userPlatformVoucherRequest) {
        UserPlatformVoucher userPlatformVoucher = new UserPlatformVoucher();
        userPlatformVoucher.setQuantity(userPlatformVoucherRequest.getQuantity());
        return userPlatformVoucher;
    }

    public UserPlatformVoucherResponse toResponse(UserPlatformVoucher userPlatformVoucher) {
        UserPlatformVoucherResponse userPlatformVoucherResponse = new UserPlatformVoucherResponse();
        userPlatformVoucherResponse.setId(userPlatformVoucher.getId());
        userPlatformVoucherResponse.setQuantity(userPlatformVoucher.getQuantity());
        userPlatformVoucherResponse.setUserId(
            userPlatformVoucher.getUser() == null ? null : userPlatformVoucher.getUser().getId()
        );
        userPlatformVoucherResponse.setPlatformVoucherId(
            userPlatformVoucher.getPlatformVoucher() == null ? null : userPlatformVoucher.getPlatformVoucher().getId()
        );
        return userPlatformVoucherResponse;
    }

    public List<UserPlatformVoucherResponse> toResponseList(List<UserPlatformVoucher> userPlatformVouchers) {
        return userPlatformVouchers.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            UserPlatformVoucherRequest userPlatformVoucherRequest,
            UserPlatformVoucher userPlatformVoucher
    ) {
        userPlatformVoucher.setQuantity(userPlatformVoucherRequest.getQuantity());
    }
}
