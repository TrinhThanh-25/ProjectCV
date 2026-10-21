package com.example.demo.testdata.promotion;

import static com.example.demo.testdata.common.MoneyTestData.money;
import static com.example.demo.testdata.common.TimeTestData.EVENT_TIME;
import static com.example.demo.testdata.common.TimeTestData.FUTURE;
import static com.example.demo.testdata.common.TimeTestData.PAST;
import static com.example.demo.testdata.shop.ShopTestData.activeShop;
import static com.example.demo.testdata.shop.ShopTestData.shop;
import static com.example.demo.testdata.user.UserTestData.activeUser;

import com.example.demo.order.entity.Checkout;
import com.example.demo.order.entity.Order;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.entity.PlatformVoucherRedemption;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.entity.ShopVoucherRedemption;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import com.example.demo.promotion.enums.DiscountType;
import java.math.BigDecimal;

public final class VoucherTestData {

    private VoucherTestData() {}

    public static PlatformVoucher platformVoucher() {
        PlatformVoucher voucher = new PlatformVoucher();
        voucher.setId(7L);
        voucher.setTitle("Platform discount");
        voucher.setDiscountType(DiscountType.PERCENTAGE);
        voucher.setDiscountValue(money("10"));
        voucher.setMinimumSpend(BigDecimal.ZERO);
        voucher.setUsageLimit(10);
        return voucher;
    }

    public static ShopVoucher shopVoucher() {
        ShopVoucher voucher = new ShopVoucher();
        voucher.setId(8L);
        voucher.setShop(shop());
        voucher.setTitle("Shop discount");
        voucher.setDiscountType(DiscountType.PERCENTAGE);
        voucher.setDiscountValue(money("10"));
        voucher.setMinimumSpend(BigDecimal.ZERO);
        voucher.setUsageLimit(10);
        return voucher;
    }

    public static PlatformVoucher activePlatformVoucher() {
        PlatformVoucher voucher = platformVoucher();
        voucher.setVoucherCode("PLATFORM10");
        voucher.setValidFrom(PAST);
        voucher.setValidUntil(FUTURE);
        return voucher;
    }

    public static PlatformVoucher expiredPlatformVoucher() {
        PlatformVoucher voucher = activePlatformVoucher();
        voucher.setValidFrom(PAST.minusDays(30));
        voucher.setValidUntil(PAST);
        return voucher;
    }

    public static PlatformVoucher upcomingPlatformVoucher() {
        PlatformVoucher voucher = activePlatformVoucher();
        voucher.setValidFrom(FUTURE);
        voucher.setValidUntil(FUTURE.plusDays(30));
        return voucher;
    }

    public static PlatformVoucher noExpiryPlatformVoucher() {
        PlatformVoucher voucher = activePlatformVoucher();
        voucher.setValidUntil(null);
        return voucher;
    }

    public static PlatformVoucher unlimitedPlatformVoucher() {
        PlatformVoucher voucher = activePlatformVoucher();
        voucher.setUsageLimit(null);
        return voucher;
    }

    public static PlatformVoucher zeroQuotaPlatformVoucher() {
        PlatformVoucher voucher = activePlatformVoucher();
        voucher.setUsageLimit(0);
        return voucher;
    }

    public static PlatformVoucher fixedAmountPlatformVoucher() {
        PlatformVoucher voucher = activePlatformVoucher();
        voucher.setDiscountType(DiscountType.FIXED_AMOUNT);
        voucher.setDiscountValue(money("20.00"));
        return voucher;
    }

    public static PlatformVoucher cappedPlatformVoucher() {
        PlatformVoucher voucher = activePlatformVoucher();
        voucher.setMaximumDiscount(money("5.00"));
        return voucher;
    }

    public static ShopVoucher activeShopVoucher() {
        ShopVoucher voucher = shopVoucher();
        voucher.setShop(activeShop());
        voucher.setVoucherCode("SHOP10");
        voucher.setValidFrom(PAST);
        voucher.setValidUntil(FUTURE);
        return voucher;
    }

    public static ShopVoucher expiredShopVoucher() {
        ShopVoucher voucher = activeShopVoucher();
        voucher.setValidFrom(PAST.minusDays(30));
        voucher.setValidUntil(PAST);
        return voucher;
    }

    public static ShopVoucher upcomingShopVoucher() {
        ShopVoucher voucher = activeShopVoucher();
        voucher.setValidFrom(FUTURE);
        voucher.setValidUntil(FUTURE.plusDays(30));
        return voucher;
    }

    public static ShopVoucher noExpiryShopVoucher() {
        ShopVoucher voucher = activeShopVoucher();
        voucher.setValidUntil(null);
        return voucher;
    }

    public static ShopVoucher unlimitedShopVoucher() {
        ShopVoucher voucher = activeShopVoucher();
        voucher.setUsageLimit(null);
        return voucher;
    }

    public static ShopVoucher zeroQuotaShopVoucher() {
        ShopVoucher voucher = activeShopVoucher();
        voucher.setUsageLimit(0);
        return voucher;
    }

    public static ShopVoucher fixedAmountShopVoucher() {
        ShopVoucher voucher = activeShopVoucher();
        voucher.setDiscountType(DiscountType.FIXED_AMOUNT);
        voucher.setDiscountValue(money("20.00"));
        return voucher;
    }

    public static ShopVoucher cappedShopVoucher() {
        ShopVoucher voucher = activeShopVoucher();
        voucher.setMaximumDiscount(money("5.00"));
        return voucher;
    }

    public static UserPlatformVoucher availableUserPlatformVoucher() {
        return userPlatformVoucher(activePlatformVoucher(), 2);
    }

    public static UserPlatformVoucher depletedUserPlatformVoucher() {
        return userPlatformVoucher(activePlatformVoucher(), 0);
    }

    public static UserPlatformVoucher expiredUserPlatformVoucher() {
        return userPlatformVoucher(expiredPlatformVoucher(), 2);
    }

    public static UserPlatformVoucher userPlatformVoucher(
        PlatformVoucher voucher,
        Integer quantity
    ) {
        UserPlatformVoucher allocation = new UserPlatformVoucher();
        allocation.setId(9L);
        allocation.setUser(activeUser());
        allocation.setPlatformVoucher(voucher);
        allocation.setQuantity(quantity);
        return allocation;
    }

    public static PlatformVoucherRedemption platformVoucherRedemption(
        Checkout checkout,
        PlatformVoucher voucher,
        BigDecimal appliedDiscount
    ) {
        return PlatformVoucherRedemption.builder()
            .id(24L)
            .checkout(checkout)
            .platformVoucher(voucher)
            .appliedDiscount(appliedDiscount)
            .redeemedAt(EVENT_TIME)
            .build();
    }

    public static ShopVoucherRedemption shopVoucherRedemption(
        Order order,
        ShopVoucher voucher,
        BigDecimal appliedDiscount
    ) {
        return ShopVoucherRedemption.builder()
            .id(25L)
            .order(order)
            .shopVoucher(voucher)
            .appliedDiscount(appliedDiscount)
            .redeemedAt(EVENT_TIME)
            .build();
    }
}
