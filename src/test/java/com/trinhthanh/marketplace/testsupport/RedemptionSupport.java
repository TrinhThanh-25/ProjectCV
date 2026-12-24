package com.trinhthanh.marketplace.testsupport;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static com.trinhthanh.marketplace.testsupport.CartSupport.applyPlatform;
import static com.trinhthanh.marketplace.testsupport.CartSupport.applyShop;
import static com.trinhthanh.marketplace.testsupport.CartSupport.cartJson;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import java.util.UUID;
import org.springframework.test.web.servlet.MockMvc;

/** Gets a voucher redeemed the way a Buyer does: apply it in the Cart, then check out. */
public final class RedemptionSupport {

    private RedemptionSupport() {}

    /** A Buyer with a verified email, an Address and {@code quantity} of the Shop's Variant in the Cart. */
    public record Shopper(Tokens buyer, UUID address) {}

    public static Shopper shopper(MockMvc mvc, IdentityDb db, Listed shop, int quantity) throws Exception {
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, shop.variant(), quantity);
        return new Shopper(buyer, OrderSupport.address(mvc, buyer));
    }

    public static String shopId(MockMvc mvc, Tokens buyer, int index) throws Exception {
        return JsonPath.read(cartJson(mvc, buyer), "$.shops[" + index + "].shopId");
    }

    /** Applies the Shop voucher to the Shopper's first Shop. */
    public static void applyShopVoucher(MockMvc mvc, Shopper shopper, UUID voucher) throws Exception {
        int status = mvc.perform(applyShop(shopper.buyer(), shopId(mvc, shopper.buyer(), 0), voucher))
                .andReturn()
                .getResponse()
                .getStatus();
        if (status != 200) {
            throw new AssertionError("apply answered " + status);
        }
    }

    public static void applyPlatformVoucher(MockMvc mvc, Shopper shopper, UUID voucher) throws Exception {
        int status = mvc.perform(applyPlatform(shopper.buyer(), voucher))
                .andReturn()
                .getResponse()
                .getStatus();
        if (status != 200) {
            throw new AssertionError("apply answered " + status);
        }
    }

    /** A new Buyer redeems this Shop voucher with a one-item checkout at the Shop; returns the checkout body. */
    public static String useShopVoucher(MockMvc mvc, IdentityDb db, Listed shop, UUID voucher) throws Exception {
        Shopper shopper = shopper(mvc, db, shop, 2);
        applyShopVoucher(mvc, shopper, voucher);
        return OrderSupport.checkoutOk(mvc, shopper.buyer(), shopper.address());
    }

    /** A new Buyer redeems this Platform voucher with a checkout at the Shop; returns the checkout body. */
    public static String usePlatformVoucher(MockMvc mvc, IdentityDb db, Listed shop, UUID voucher) throws Exception {
        Shopper shopper = shopper(mvc, db, shop, 2);
        applyPlatformVoucher(mvc, shopper, voucher);
        return OrderSupport.checkoutOk(mvc, shopper.buyer(), shopper.address());
    }
}
