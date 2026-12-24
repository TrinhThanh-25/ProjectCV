package com.trinhthanh.marketplace.promotion.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.promotion.exception.PromotionErrorCode;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shop.api.ShopApi;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * Writes of vouchers. Not transactional itself: each write is one transaction in {@link VoucherWriter}, so a
 * unique violation can be answered in a fresh one. The constraint name decides the answer (concurrency.md: the
 * database decides, never an earlier read).
 */
@Service
public class VoucherService {

    private static final Logger log = LoggerFactory.getLogger(VoucherService.class);

    private final VoucherWriter writer;
    private final ShopApi shops;

    VoucherService(VoucherWriter writer, ShopApi shops) {
        this.writer = writer;
        this.shops = shops;
    }

    /** Creates a Platform voucher. {@code kind} is a {@code PlatformKind} name and {@code code} is already uppercase. */
    public VoucherView createPlatform(
            UserId admin, String kind, String code, VoucherDetails details, @Nullable IdempotentRequest key) {
        try {
            VoucherView view = writer.createPlatform(admin, kind, code, details, key);
            log.info("Platform voucher {} created by role ADMIN", view.id());
            return view;
        } catch (DataIntegrityViolationException ex) {
            if (violated(ex, "uk_vouchers_platform_code")) {
                throw new DomainException(PromotionErrorCode.PROMOTION_CODE_TAKEN);
            }
            throw ex;
        }
    }

    public VoucherView editPlatform(UUID id, VoucherDetails details) {
        VoucherView view = writer.editPlatform(id, details);
        log.info("Platform voucher {} edited by role ADMIN", view.id());
        return view;
    }

    public void deactivatePlatform(UUID id) {
        writer.deactivatePlatform(id);
        log.info("Platform voucher {} deactivated by role ADMIN", id);
    }

    /** Creates a voucher of the Seller's own Shop. The Shop comes from the principal, never from the request. */
    public VoucherView createShop(UserId seller, String code, VoucherDetails details, @Nullable IdempotentRequest key) {
        UUID shopId = shops.sellerShop(seller).id().value();
        try {
            VoucherView view = writer.createShop(seller, shopId, code, details, key);
            log.info("Shop voucher {} created by role SELLER", view.id());
            return view;
        } catch (DataIntegrityViolationException ex) {
            if (violated(ex, "uk_vouchers_shop_code")) {
                throw new DomainException(PromotionErrorCode.PROMOTION_CODE_TAKEN);
            }
            throw ex;
        }
    }

    public VoucherView editShop(UserId seller, UUID id, VoucherDetails details) {
        VoucherView view = writer.editShop(shops.sellerShop(seller).id().value(), id, details);
        log.info("Shop voucher {} edited by role SELLER", view.id());
        return view;
    }

    public void deactivateShop(UserId seller, UUID id) {
        writer.deactivateShop(shops.sellerShop(seller).id().value(), id);
        log.info("Shop voucher {} deactivated by role SELLER", id);
    }

    /** Reads the constraint name Hibernate took from the driver's error, not the message text. */
    private static boolean violated(DataIntegrityViolationException ex, String constraint) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException c) {
                return constraint.equals(c.getConstraintName());
            }
        }
        return false;
    }
}
