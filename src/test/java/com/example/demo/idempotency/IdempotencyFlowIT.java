package com.example.demo.idempotency;

import static org.assertj.core.api.Assertions.*;
import com.example.demo.config.EndToEndIntegrationSupport;
import java.util.Map;
import org.junit.jupiter.api.Test;

class IdempotencyFlowIT extends EndToEndIntegrationSupport {
    @Test void realHttpReplaysCreationAndMergedSourceAfterResponseLoss() throws Exception {
        var first=products.catalog();var target=products.catalog();var browser=browser();
        Long actor=register(browser,"idempotency-browser");
        var address=Map.of("recipientName","Flow recipient","recipientPhone","0901234567","addressText","original","isDefault",true);
        var created=browser.post("/api/me/addresses",address,"address-command");
        assertThat(created.statusCode()).isEqualTo(201);
        var replay=browser.post("/api/me/addresses",address,"address-command");
        assertThat(replay.body()).isEqualTo(created.body());
        assertThat(replay.headers().firstValue("Location")).isEqualTo(created.headers().firstValue("Location"));
        json(browser.post("/api/me/cart/items",Map.of("productVariantId",first.variantId(),"quantity",2)),200);
        json(browser.post("/api/me/cart/items",Map.of("productVariantId",target.variantId(),"quantity",3)),200);
        Long sourceId=jdbc.queryForObject("select ci.id from cart_items ci join carts c on c.id=ci.cart_id where c.user_id=? and ci.product_variant_id=?",Long.class,actor,first.variantId());
        Long targetId=jdbc.queryForObject("select ci.id from cart_items ci join carts c on c.id=ci.cart_id where c.user_id=? and ci.product_variant_id=?",Long.class,actor,target.variantId());
        String path="/api/me/cart/items/"+sourceId+"/change-variant";
        var changed=browser.post(path,Map.of("targetProductVariantId",target.variantId()),"variant-command");
        var result=json(changed,200);assertThat(result.get("resultingItemId").asLong()).isEqualTo(targetId);
        assertThat(result.get("merged").asBoolean()).isTrue();
        var repeat=browser.post(path,Map.of("targetProductVariantId",target.variantId()),"variant-command");
        assertThat(repeat.statusCode()).isEqualTo(200);assertThat(repeat.body()).isEqualTo(changed.body());
        json(browser.put("/api/me/cart/items/"+targetId+"/quantity",Map.of("quantity",4)),200);
        assertThat(jdbc.queryForObject("select quantity from cart_items where id=?",Integer.class,targetId)).isEqualTo(4);
        assertThat(jdbc.queryForObject("select count(*) from idempotency_records",Long.class)).isEqualTo(2);
    }
    @Test void realHttpCheckoutAndPaymentReplayAcrossMultipleShops() throws Exception {
        var first=products.catalog();var second=products.catalog();var browser=browser();
        Long actor=register(browser,"idempotency-checkout");
        Long address=createAddress(browser,"delivery snapshot");
        json(browser.post("/api/me/cart/items",Map.of("productVariantId",first.variantId(),"quantity",2)),200);
        json(browser.post("/api/me/cart/items",Map.of("productVariantId",second.variantId(),"quantity",1)),200);
        var command=Map.of("addressId",address,"paymentMethod","COD");
        var checkout=browser.post("/api/me/cart/checkout",command,"checkout-command");
        assertThat(checkout.statusCode()).isEqualTo(200);
        var replay=browser.post("/api/me/cart/checkout",command,"checkout-command");
        assertThat(replay.statusCode()).isEqualTo(200);assertThat(replay.body()).isEqualTo(checkout.body());
        var orders=jdbc.queryForList("select o.id from orders o join checkouts c on c.id=o.checkout_id where c.user_id=?",Long.class,actor);
        assertThat(orders).hasSize(2);
        assertThat(jdbc.queryForObject("select reserved_quantity from inventories where product_variant_id=?",Integer.class,first.variantId())).isEqualTo(4);
        assertThat(jdbc.queryForObject("select reserved_quantity from inventories where product_variant_id=?",Integer.class,second.variantId())).isEqualTo(3);
        for(Long order:orders){
            String path="/api/me/orders/"+order+"/pay",key="pay-"+order;
            var paid=browser.post(path,null,key);assertThat(paid.statusCode()).isEqualTo(200);assertThat(paid.body()).isEmpty();
            var again=browser.post(path,null,key);assertThat(again.statusCode()).isEqualTo(200);assertThat(again.body()).isEmpty();
        }
        assertThat(jdbc.queryForObject("select count(*) from payments where payment_status='SUCCESS'",Long.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("select count(*) from idempotency_records",Long.class)).isEqualTo(4);
    }

}
