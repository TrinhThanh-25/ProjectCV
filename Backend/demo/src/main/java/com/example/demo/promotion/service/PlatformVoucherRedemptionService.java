package com.example.demo.promotion.service;

import com.example.demo.order.entity.Checkout;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.entity.PlatformVoucherRedemption;
import java.math.BigDecimal;

public interface PlatformVoucherRedemptionService {
    BigDecimal calculateAppliedDiscount(Checkout checkout, PlatformVoucher voucher);

    PlatformVoucherRedemption createPlatformVoucherRedemption(
        Checkout checkout,
        PlatformVoucher voucher
    );
}
