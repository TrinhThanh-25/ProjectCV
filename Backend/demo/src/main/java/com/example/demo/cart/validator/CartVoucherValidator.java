package com.example.demo.cart.validator;

import com.example.demo.promotion.converter.ShopVoucherConverter;
import com.example.demo.promotion.converter.UserPlatformVoucherConverter;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import com.example.demo.promotion.util.VoucherUtils;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

@Component
public class CartVoucherValidator {

    private final ShopVoucherConverter shopVoucherConverter;
    private final UserPlatformVoucherConverter userPlatformVoucherConverter;

    public CartVoucherValidator(
        ShopVoucherConverter shopVoucherConverter,
        UserPlatformVoucherConverter userPlatformVoucherConverter
    ) {
        this.shopVoucherConverter = shopVoucherConverter;
        this.userPlatformVoucherConverter = userPlatformVoucherConverter;
    }

    public boolean validatePlatformEligibility(
        BigDecimal subtotal,
        PlatformVoucher voucher,
        UserPlatformVoucher allocation,
        long usedCount
    ) {
        return (
            VoucherUtils.meetsMinimumSpend(subtotal, voucher.getMinimumSpend()) &&
            Boolean.TRUE.equals(
                userPlatformVoucherConverter.toSummaryResponse(allocation, usedCount).getAvailable()
            )
        );
    }

    public boolean validateShopEligibility(
        BigDecimal subtotal,
        ShopVoucher voucher,
        long usedCount
    ) {
        return (
            VoucherUtils.meetsMinimumSpend(subtotal, voucher.getMinimumSpend()) &&
            Boolean.TRUE.equals(
                shopVoucherConverter.toSummaryResponse(voucher, usedCount).getAvailable()
            )
        );
    }
}
