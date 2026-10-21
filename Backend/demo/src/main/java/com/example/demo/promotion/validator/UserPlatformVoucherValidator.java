package com.example.demo.promotion.validator;

import com.example.demo.promotion.entity.UserPlatformVoucher;
import com.example.demo.promotion.exception.VoucherInactiveException;
import com.example.demo.promotion.exception.VoucherQuotaExceededException;
import com.example.demo.promotion.util.VoucherUtils;
import org.springframework.stereotype.Component;

@Component
public class UserPlatformVoucherValidator {

    public UserPlatformVoucherValidator() {}

    public void validateUserPlatformVoucher(UserPlatformVoucher allocation) {
        if (
            allocation == null ||
            allocation.getQuantity() == null ||
            !VoucherUtils.hasRemainingUsage(allocation.getQuantity())
        ) {
            throw new VoucherQuotaExceededException(
                "User platform voucher has no remaining quantity"
            );
        }
        if (
            !VoucherUtils.isActive(
                allocation.getPlatformVoucher().getValidFrom(),
                allocation.getPlatformVoucher().getValidUntil()
            )
        ) {
            throw new VoucherInactiveException("User platform voucher is expired");
        }
    }
}
