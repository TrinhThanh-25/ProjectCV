package com.example.demo.fixture.promotion;

import static com.example.demo.testdata.common.UniqueTestData.unique;

import com.example.demo.fixture.common.JpaFixtureSupport;
import com.example.demo.order.entity.Checkout;
import com.example.demo.order.entity.Order;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.entity.PlatformVoucherRedemption;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.entity.ShopVoucherRedemption;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import com.example.demo.promotion.enums.DiscountType;
import com.example.demo.shop.entity.Shop;
import com.example.demo.user.entity.User;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.transaction.PlatformTransactionManager;

public final class VoucherFixtures extends JpaFixtureSupport {

    public VoucherFixtures(
        EntityManager entityManager,
        PlatformTransactionManager transactionManager
    ) {
        super(entityManager, transactionManager);
    }

    public Long platformVoucher(Integer limit) {
        return persistFixture(() -> {
            PlatformVoucher voucher = new PlatformVoucher();
            voucher.setTitle("Platform discount");
            voucher.setVoucherCode(unique("pv_"));
            voucher.setDiscountType(DiscountType.PERCENTAGE);
            voucher.setDiscountValue(BigDecimal.TEN);
            voucher.setMinimumSpend(BigDecimal.ZERO);
            voucher.setUsageLimit(limit);
            entityManager.persist(voucher);
            return voucher.getId();
        });
    }

    public Long shopVoucher(Long shopId, Integer limit) {
        return persistFixture(() -> {
            ShopVoucher voucher = new ShopVoucher();
            voucher.setShop(entityManager.getReference(Shop.class, shopId));
            voucher.setTitle("Shop discount");
            voucher.setVoucherCode(unique("sv_"));
            voucher.setDiscountType(DiscountType.PERCENTAGE);
            voucher.setDiscountValue(BigDecimal.TEN);
            voucher.setMinimumSpend(BigDecimal.ZERO);
            voucher.setUsageLimit(limit);
            entityManager.persist(voucher);
            return voucher.getId();
        });
    }

    public Long allocation(Long userId, Long voucherId, int quantity) {
        return persistFixture(() -> {
            UserPlatformVoucher allocation = new UserPlatformVoucher();
            allocation.setUser(entityManager.getReference(User.class, userId));
            allocation.setPlatformVoucher(
                entityManager.getReference(PlatformVoucher.class, voucherId)
            );
            allocation.setQuantity(quantity);
            entityManager.persist(allocation);
            return allocation.getId();
        });
    }

    public Long platformRedemption(Long checkoutId, Long voucherId) {
        return persistFixture(() -> {
            PlatformVoucherRedemption redemption = PlatformVoucherRedemption.builder()
                .checkout(entityManager.getReference(Checkout.class, checkoutId))
                .platformVoucher(entityManager.getReference(PlatformVoucher.class, voucherId))
                .appliedDiscount(BigDecimal.TEN)
                .redeemedAt(Instant.now().minus(1, ChronoUnit.MINUTES))
                .build();
            entityManager.persist(redemption);
            return redemption.getId();
        });
    }

    public Long shopRedemption(Long orderId, Long voucherId) {
        return persistFixture(() -> {
            ShopVoucherRedemption redemption = ShopVoucherRedemption.builder()
                .order(entityManager.getReference(Order.class, orderId))
                .shopVoucher(entityManager.getReference(ShopVoucher.class, voucherId))
                .appliedDiscount(BigDecimal.TEN)
                .redeemedAt(Instant.now().minus(1, ChronoUnit.MINUTES))
                .build();
            entityManager.persist(redemption);
            return redemption.getId();
        });
    }
}
