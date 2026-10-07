package com.example.demo.promotion.service;

import com.example.demo.promotion.entity.UserPlatformVoucher;
import com.example.demo.promotion.repository.UserPlatformVoucherRepository;
import com.example.demo.promotion.enums.DiscountType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import com.example.demo.promotion.converter.PlatformVoucherConverter;
import com.example.demo.promotion.converter.ShopVoucherConverter;
import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.dto.response.ShopVoucherDetailResponse;
import com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.repository.PlatformVoucherRepository;
import com.example.demo.promotion.repository.ShopVoucherRepository;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.promotion.enums.RedemptionStatus;
import com.example.demo.shop.enums.ShopStatus;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class VoucherServiceImpl implements VoucherService {
    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final PlatformVoucherRepository platformVoucherRepository;
    private final UserPlatformVoucherRepository userPlatformVoucherRepository;
    private final ShopVoucherRepository shopVoucherRepository;
    private final PlatformVoucherConverter platformVoucherConverter;
    private final ShopVoucherConverter shopVoucherConverter;

    public VoucherServiceImpl(
            PlatformVoucherRepository platformVoucherRepository,
            UserPlatformVoucherRepository userPlatformVoucherRepository,
            ShopVoucherRepository shopVoucherRepository,
            PlatformVoucherConverter platformVoucherConverter,
            ShopVoucherConverter shopVoucherConverter) {
        this.platformVoucherRepository = platformVoucherRepository;
        this.userPlatformVoucherRepository = userPlatformVoucherRepository;
        this.shopVoucherRepository = shopVoucherRepository;
        this.platformVoucherConverter = platformVoucherConverter;
        this.shopVoucherConverter = shopVoucherConverter;
    }

    @Override
    public List<PlatformVoucherSummaryResponse> getUserPlatformVouchers(Long userId) {
        List<UserPlatformVoucher> allocations = userPlatformVoucherRepository
                .findByUserIdAndPlatformVoucherValidUntilGreaterThanEqual(
                        userId,
                        LocalDateTime.now()
                );
        return platformVoucherConverter.toSummaryResponseListFromAllocations(allocations);
    }

    @Override
    public PlatformVoucherDetailResponse getPlatformVoucherForUser(Long userId, Long voucherId) {
        UserPlatformVoucher allocation = userPlatformVoucherRepository
                .findByUserIdAndPlatformVoucherIdAndPlatformVoucherValidUntilGreaterThanEqual(
                        userId,
                        voucherId,
                        LocalDateTime.now()
                )
                .orElseThrow(() -> new ResourceNotFoundException("Platform voucher not found"));
        return platformVoucherConverter.toDetailResponse(allocation);
    }

    @Override
    public List<ShopVoucherSummaryResponse> getShopVouchers(Long shopId) {
        LocalDateTime now = LocalDateTime.now();
        List<ShopVoucher> shopVouchers = shopVoucherRepository
                .findByShopIdAndShopShopStatusAndValidUntilGreaterThanEqual(
                        shopId,
                        ShopStatus.ACTIVE,
                        now
                );
        return shopVoucherConverter.toSummaryResponseList(shopVouchers);
    }

    @Override
    public ShopVoucherDetailResponse getShopVoucher(Long shopId, Long voucherId) {
        ShopVoucher shopVoucher = shopVoucherRepository
                .findByIdAndShopIdAndShopShopStatusAndValidUntilGreaterThanEqual(
                        voucherId,
                        shopId,
                        ShopStatus.ACTIVE,
                        LocalDateTime.now()
                )
                .orElseThrow(() -> new ResourceNotFoundException("Shop voucher not found"));
        return shopVoucherConverter.toDetailResponse(shopVoucher);
    }

    @Override
    public List<PlatformVoucherSummaryResponse> getPlatformVouchers() {
        LocalDateTime now = LocalDateTime.now();
        List<PlatformVoucher> platformVouchers = platformVoucherRepository
                .findByValidUntilGreaterThanEqual(now);
        return platformVoucherConverter.toSummaryResponseList(platformVouchers);
    }

    @Override
    public PlatformVoucherDetailResponse getPlatformVoucher(Long voucherId) {
        LocalDateTime now = LocalDateTime.now();
        PlatformVoucher platformVoucher = platformVoucherRepository
                .findByIdAndValidUntilGreaterThanEqual(
                        voucherId,
                        now
                )
                .orElseThrow(() -> new ResourceNotFoundException("Platform voucher not found"));
        return platformVoucherConverter.toDetailResponse(platformVoucher);
    }

    @Override
    public ShopVoucher getApplicableShopVoucher(Long shopId, Long voucherId) {
        LocalDateTime now = LocalDateTime.now();
        ShopVoucher voucher = shopVoucherRepository
                .findByIdAndShopIdAndShopShopStatusAndValidFromLessThanEqualAndValidUntilGreaterThanEqual(
                        voucherId,
                        shopId,
                        ShopStatus.ACTIVE,
                        now,
                        now
                )
                .orElseThrow(() -> new ResourceNotFoundException("Shop voucher not found"));
        if (!hasRemainingUsage(voucher)) {
            throw new IllegalArgumentException("Shop voucher has no remaining usage");
        }
        return voucher;
    }

    @Override
    public PlatformVoucher getAvailablePlatformVoucher(Long userId, Long voucherId) {
        UserPlatformVoucher allocation = userPlatformVoucherRepository
                .findByUserIdAndPlatformVoucherId(userId, voucherId)
                .orElseThrow(() -> new ResourceNotFoundException("Platform voucher not found"));
        if (allocation.getQuantity() == null || allocation.getQuantity() <= 0) {
            throw new IllegalArgumentException("Platform voucher has no remaining usage");
        }
        PlatformVoucher voucher = allocation.getPlatformVoucher();
        validateVoucherPeriod(voucher);
        return voucher;
    }

    @Override
    public void validatePlatformVoucherMinimumSpend(PlatformVoucher voucher, BigDecimal eligibleTotal) {
        if (eligibleTotal == null) {
            throw new IllegalArgumentException("Eligible total is required");
        }
        if (voucher.getMinimumSpend() != null
                && eligibleTotal.compareTo(voucher.getMinimumSpend()) < 0) {
            throw new IllegalArgumentException("Cart does not meet platform voucher minimum spend");
        }
    }

    @Override
    public BigDecimal calculateDiscount(ShopVoucher voucher, BigDecimal subtotal) {
        if (voucher == null || !hasRemainingUsage(voucher) || !isVoucherApplicable(
                voucher.getValidFrom(),
                voucher.getValidUntil(),
                voucher.getMinimumSpend(),
                subtotal
        )) {
            return ZERO;
        }
        return calculateDiscount(
                voucher.getDiscountType(),
                voucher.getDiscountValue(),
                voucher.getMaximumDiscount(),
                subtotal
        );
    }

    @Override
    public BigDecimal calculateDiscount(PlatformVoucher voucher, BigDecimal subtotal) {
        if (voucher == null || !isVoucherApplicable(
                voucher.getValidFrom(),
                voucher.getValidUntil(),
                voucher.getMinimumSpend(),
                subtotal
        )) {
            return ZERO;
        }
        return calculateDiscount(
                voucher.getDiscountType(),
                voucher.getDiscountValue(),
                voucher.getMaximumDiscount(),
                subtotal
        );
    }

    private BigDecimal calculateDiscount(
            DiscountType type,
            BigDecimal value,
            BigDecimal maximumDiscount,
            BigDecimal subtotal) {
        if (type == null || value == null || subtotal.signum() <= 0) {
            return ZERO;
        }
        BigDecimal discount = type == DiscountType.PERCENTAGE
                ? subtotal.multiply(value).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                : value;
        if (maximumDiscount != null) {
            discount = discount.min(maximumDiscount);
        }
        return discount.min(subtotal).max(ZERO);
    }

    private boolean isVoucherApplicable(
            LocalDateTime validFrom,
            LocalDateTime validUntil,
            BigDecimal minimumSpend,
            BigDecimal subtotal) {
        if (subtotal == null || subtotal.signum() <= 0) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        return (validFrom == null || !validFrom.isAfter(now))
                && (validUntil == null || !validUntil.isBefore(now))
                && (minimumSpend == null || subtotal.compareTo(minimumSpend) >= 0);
    }

    private boolean hasRemainingUsage(ShopVoucher voucher) {
        if (voucher.getUsageLimit() == null) {
            return true;
        }
        long appliedRedemptions = voucher.getRedemptions() == null
                ? 0L
                : voucher.getRedemptions().stream()
                        .filter(redemption -> redemption.getRedemptionStatus() == RedemptionStatus.APPLIED)
                        .count();
        return appliedRedemptions < voucher.getUsageLimit();
    }

    private void validateVoucherPeriod(PlatformVoucher voucher) {
        LocalDateTime now = LocalDateTime.now();
        if (voucher == null
                || (voucher.getValidFrom() != null && voucher.getValidFrom().isAfter(now))
                || (voucher.getValidUntil() != null && voucher.getValidUntil().isBefore(now))) {
            throw new IllegalArgumentException("Platform voucher is not active");
        }
    }

}
