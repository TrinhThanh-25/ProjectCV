package com.example.demo.promotion.service;

import com.example.demo.order.entity.Order;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.entity.ShopVoucherRedemption;
import java.math.BigDecimal;

public interface ShopVoucherRedemptionService {
    BigDecimal calculateAppliedDiscount(Order order, ShopVoucher voucher);

    ShopVoucherRedemption createShopVoucherRedemption(Order order, ShopVoucher voucher);
}
