package com.example.demo.idempotency;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.example.demo.config.ApiIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.payment.enums.PaymentStatus;
import com.example.demo.user.entity.User;
import com.example.demo.user.enums.PermissionName;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class ProtectedOperationsControllerIT extends ApiIntegrationSupport {
    @Autowired PasswordEncoder passwords;
    ProductFixtures.Catalog catalog;Long buyer,cart,item,address;
    @BeforeEach void fixtures(){
        catalog=products.catalog();buyer=identities.user(PermissionName.CART_MANAGE,PermissionName.ORDER_MANAGE,
            PermissionName.PAYMENT_MANAGE,PermissionName.ADDRESS_MANAGE,PermissionName.REVIEW_MANAGE);
        cart=carts.cart(buyer);item=carts.item(cart,catalog.variantId(),2,true);address=users.address(buyer,true);
        inTransaction(()->{entityManager.find(User.class,buyer).setPassword(passwords.encode("old-password"));return null;});
    }

    @Test void checkoutRequiresKeyAndReplaysWithoutCreatingAnotherOrderOrReservation() throws Exception {
        var body=Map.of("addressId",address,"paymentMethod","COD");
        mvc.perform(req(post("/api/me/cart/checkout"),body,null)).andExpect(status().isBadRequest());
        MockHttpServletResponse first=mvc.perform(req(post("/api/me/cart/checkout"),body,"checkout"))
            .andExpect(status().isOk()).andReturn().getResponse();
        Long reserved=jdbc.queryForObject("select reserved_quantity from inventories where product_variant_id=?",Long.class,catalog.variantId());
        MockHttpServletResponse replay=mvc.perform(req(post("/api/me/cart/checkout"),body,"checkout")).andExpect(status().isOk()).andReturn().getResponse();
        assertThat(replay.getContentAsByteArray()).isEqualTo(first.getContentAsByteArray());
        assertThat(jdbc.queryForObject("select count(*) from checkouts",Long.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from payments",Long.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select reserved_quantity from inventories where product_variant_id=?",Long.class,catalog.variantId())).isEqualTo(reserved);
        mvc.perform(req(post("/api/me/cart/checkout"),Map.of("addressId",address,"paymentMethod","MOMO"),"checkout")).andExpect(status().isConflict());
    }
    @Test void checkoutBusinessFailureLeavesNoClaimAndSameKeyCanExecuteAfterCorrection() throws Exception {
        jdbc.update("update cart_items set is_selected=false where id=?",item);
        var body=Map.of("addressId",address,"paymentMethod","COD");
        mvc.perform(req(post("/api/me/cart/checkout"),body,"retry-after-abort")).andExpect(status().isBadRequest());
        assertThat(count()).isZero();assertThat(jdbc.queryForObject("select count(*) from checkouts",Long.class)).isZero();
        jdbc.update("update cart_items set is_selected=true where id=?",item);
        mvc.perform(req(post("/api/me/cart/checkout"),body,"retry-after-abort")).andExpect(status().isOk());
    }
    @Test void paymentReplaysOriginalEmptySuccessInsteadOfPendingValidationFailure() throws Exception {
        var purchase=orders.purchase(buyer,catalog,OrderStatus.PENDING);payments.payment(purchase.orderId(),PaymentStatus.PENDING);
        String path="/api/me/orders/"+purchase.orderId()+"/pay";
        mvc.perform(req(post(path),null,null)).andExpect(status().isBadRequest());
        var first=mvc.perform(req(post(path),null,"pay")).andExpect(status().isOk()).andReturn().getResponse();
        var paidAt=jdbc.queryForObject("select paid_at from payments where order_id=?",Object.class,purchase.orderId());
        var replay=mvc.perform(req(post(path),null,"pay")).andExpect(status().isOk()).andReturn().getResponse();
        assertThat(first.getContentAsByteArray()).isEmpty();assertThat(replay.getContentAsByteArray()).isEmpty();
        assertThat(jdbc.queryForObject("select paid_at from payments where order_id=?",Object.class,purchase.orderId())).isEqualTo(paidAt);
        mvc.perform(req(post(path),null,"new-payment-intent")).andExpect(status().isConflict());assertThat(count()).isEqualTo(1);
    }
    @Test void paymentOrderPathIsPartOfFingerprintAndForeignOwnershipIsEnforced() throws Exception {
        var a=orders.purchase(buyer,catalog,OrderStatus.PENDING);var b=orders.purchase(buyer,catalog,OrderStatus.PENDING);
        payments.payment(a.orderId(),PaymentStatus.PENDING);payments.payment(b.orderId(),PaymentStatus.PENDING);
        mvc.perform(req(post("/api/me/orders/"+a.orderId()+"/pay"),null,"order-path")).andExpect(status().isOk());
        mvc.perform(req(post("/api/me/orders/"+b.orderId()+"/pay"),null,"order-path")).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("select payment_status from payments where order_id=?",String.class,b.orderId())).isEqualTo("PENDING");
    }
    @Test void addressReplaysOriginalLocationAndBodyAfterResourceChanges() throws Exception {
        Map<String,Object> body=addressBody();
        mvc.perform(req(post("/api/me/addresses"),body,null)).andExpect(status().isBadRequest());
        var first=mvc.perform(req(post("/api/me/addresses"),body,"address")).andExpect(status().isCreated()).andReturn().getResponse();
        Long created=objectMapper.readTree(first.getContentAsString()).get("id").asLong();
        jdbc.update("update addresses set address_text='later' where id=?",created);
        var replay=mvc.perform(req(post("/api/me/addresses"),body,"address")).andExpect(status().isCreated()).andReturn().getResponse();
        assertThat(replay.getHeader("Location")).isEqualTo(first.getHeader("Location"));
        assertThat(replay.getContentAsByteArray()).isEqualTo(first.getContentAsByteArray());
        assertThat(jdbc.queryForObject("select count(*) from addresses where user_id=?",Long.class,buyer)).isEqualTo(2);
        body.put("addressText","another");mvc.perform(req(post("/api/me/addresses"),body,"address")).andExpect(status().isConflict());
    }
    @Test void addressOmittedNullAndFalseDefaultAreEquivalent() throws Exception {
        var body=addressBody();mvc.perform(req(post("/api/me/addresses"),body,"defaults")).andExpect(status().isCreated());
        body.put("isDefault",null);mvc.perform(req(post("/api/me/addresses"),body,"defaults")).andExpect(status().isCreated());
        body.put("isDefault",false);mvc.perform(req(post("/api/me/addresses"),body,"defaults")).andExpect(status().isCreated());
        assertThat(count()).isEqualTo(1);
    }
    @Test void addressPersistenceFailureRollsBackDefaultChangesAndClaim() throws Exception {
        jdbc.execute("alter table addresses add constraint ck_test_address_abort check (address_text <> 'reject-this') not valid");
        var body=addressBody();body.put("addressText","reject-this");body.put("isDefault",true);
        try {
            mvc.perform(req(post("/api/me/addresses"),body,"address-abort")).andExpect(status().isConflict());
            assertThat(count()).isZero();
            assertThat(jdbc.queryForObject("select count(*) from addresses where user_id=?",Long.class,buyer)).isEqualTo(1);
            assertThat(jdbc.queryForObject("select is_default from addresses where id=?",Boolean.class,address)).isTrue();
        } finally { jdbc.execute("alter table addresses drop constraint ck_test_address_abort"); }
        mvc.perform(req(post("/api/me/addresses"),body,"address-abort")).andExpect(status().isCreated());
        assertThat(count()).isEqualTo(1);
    }
    @Test void reviewReplaysOriginalEvenAfterCurrentReviewChanges() throws Exception {
        var purchase=orders.purchase(buyer,catalog,OrderStatus.COMPLETED);String path=reviewPath(purchase);
        var body=new LinkedHashMap<String,Object>();body.put("rating",5);body.put("comment","original");
        mvc.perform(req(post(path),body,null)).andExpect(status().isBadRequest());
        var first=mvc.perform(req(post(path),body,"review")).andExpect(status().isOk()).andReturn().getResponse();
        jdbc.update("update reviews set rating=3, comment='later' where order_item_id=?",purchase.itemId());
        body.put("imageIds",List.of());
        var replay=mvc.perform(req(post(path),body,"review")).andExpect(status().isOk()).andReturn().getResponse();
        assertThat(replay.getContentAsByteArray()).isEqualTo(first.getContentAsByteArray());
        body.put("rating",4);mvc.perform(req(post(path),body,"review")).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("select count(*) from reviews",Long.class)).isEqualTo(1);
    }
    @Test void reviewFailureRollsBackClaimAndImageInputsDoNotTriggerStorageCalls() throws Exception {
        var purchase=orders.purchase(buyer,catalog,OrderStatus.COMPLETED);
        var body=Map.of("rating",5,"imageIds",List.of(Long.MAX_VALUE));
        mvc.perform(req(post(reviewPath(purchase)),body,"bad-image")).andExpect(status().isNotFound());
        assertThat(count()).isZero();assertThat(jdbc.queryForObject("select count(*) from reviews",Long.class)).isZero();
    }
    @Test void passwordReplaysWithoutCheckingOldPasswordAndStoresNoCredentials() throws Exception {
        var body=Map.of("currentPassword","old-password","newPassword","new-password");
        mvc.perform(req(put("/api/auth/password"),body,null)).andExpect(status().isBadRequest());
        mvc.perform(req(put("/api/auth/password"),body,"password")).andExpect(status().isNoContent());
        String hash=jdbc.queryForObject("select password from users where id=?",String.class,buyer);
        mvc.perform(req(put("/api/auth/password"),body,"password")).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select password from users where id=?",String.class,buyer)).isEqualTo(hash);
        assertThat(passwords.matches("new-password",hash)).isTrue();
        mvc.perform(req(put("/api/auth/password"),Map.of("currentPassword","old-password","newPassword","another-password"),"password"))
            .andExpect(status().isConflict());
        mvc.perform(req(put("/api/auth/password"),body,"different-command")).andExpect(status().isBadRequest());
        String record=jdbc.queryForObject("select row_to_json(r)::text from idempotency_records r",String.class);
        assertThat(record).doesNotContain("old-password","new-password",hash);assertThat(count()).isEqualTo(1);
    }
    @Test void passwordFailureDoesNotCacheFailureAndChangedInputCanClaimAfterRollback() throws Exception {
        mvc.perform(req(put("/api/auth/password"),Map.of("currentPassword","wrong-password","newPassword","new-password"),"correct-later")).andExpect(status().isBadRequest());
        assertThat(count()).isZero();
        mvc.perform(req(put("/api/auth/password"),Map.of("currentPassword","old-password","newPassword","new-password"),"correct-later")).andExpect(status().isNoContent());
    }
    @Test void permissionRevocationAndCsrfStillApplyToReplay() throws Exception {
        var body=addressBody();mvc.perform(req(post("/api/me/addresses"),body,"revoked")).andExpect(status().isCreated());
        jdbc.update("delete from role_permissions where permission_id in (select id from permissions where permission_name='ADDRESS_MANAGE')");
        mvc.perform(req(post("/api/me/addresses"),body,"revoked")).andExpect(status().isForbidden());
        mvc.perform(post("/api/me/addresses").cookie(accessToken(buyer)).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)).header("Idempotency-Key","revoked"))
            .andExpect(status().isForbidden());
        assertThat(count()).isEqualTo(1);
    }
    @Test void sameTextKeyIsIndependentAcrossOperationsAndPrincipals() throws Exception {
        mvc.perform(req(post("/api/me/addresses"),addressBody(),"shared")).andExpect(status().isCreated());
        mvc.perform(req(put("/api/auth/password"),Map.of("currentPassword","old-password","newPassword","new-password"),"shared")).andExpect(status().isNoContent());
        Long other=identities.user(PermissionName.ADDRESS_MANAGE);
        mvc.perform(withCsrf(post("/api/me/addresses")).cookie(accessToken(other)).header("Idempotency-Key","shared").contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(addressBody())))
            .andExpect(status().isCreated());assertThat(count()).isEqualTo(3);
    }
    private String reviewPath(OrderFixtures.Purchase p){return "/api/me/orders/"+p.orderId()+"/items/"+p.itemId()+"/review";}
    private Map<String,Object> addressBody(){var body=new LinkedHashMap<String,Object>();body.put("recipientName","Alice");body.put("recipientPhone","0901234567");body.put("addressText","original");return body;}
    private MockHttpServletRequestBuilder req(MockHttpServletRequestBuilder request,Object body,String key)throws Exception {
        var req=withCsrf(request).cookie(accessToken(buyer));if(key!=null)req.header("Idempotency-Key",key);
        return body==null?req:req.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
    }
    private long count(){return jdbc.queryForObject("select count(*) from idempotency_records",Long.class);}
}
