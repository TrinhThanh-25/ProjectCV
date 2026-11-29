package com.example.demo.idempotency;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.example.demo.config.ApiIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.user.enums.PermissionName;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class CartCommandControllerIT extends ApiIntegrationSupport {
    ProductFixtures.Catalog sourceCatalog,targetCatalog;
    Long buyer,cart,source;
    @BeforeEach void cartFixture(){
        sourceCatalog=products.catalog();targetCatalog=products.catalog();
        buyer=identities.user(PermissionName.CART_MANAGE);cart=carts.cart(buyer);
        source=carts.item(cart,sourceCatalog.variantId(),2,true);
    }
    @Test void quantityIsAnAbsoluteUnkeyedOperation() throws Exception {
        mvc.perform(quantity(source,3)).andExpect(status().isOk()).andExpect(jsonPath("$.totalQuantity").value(3));
        mvc.perform(quantity(source,3).header("Idempotency-Key","ignored-for-quantity")).andExpect(status().isOk());
        assertThat(quantityInDb(source)).isEqualTo(3);assertThat(records()).isZero();
    }
    @Test void removedMixedRouteCannotMutateTheCart() throws Exception {
        mvc.perform(json(withCsrf(put("/api/me/cart/items/{id}",source)),Map.of("quantity",7,"productVariantId",targetCatalog.variantId())))
            .andExpect(status().isMethodNotAllowed());
        assertThat(quantityInDb(source)).isEqualTo(2);
    }
    @Test void crossOperationRequestFieldsAreRejected() throws Exception {
        mvc.perform(json(withCsrf(put("/api/me/cart/items/{id}/quantity",source)),Map.of("quantity",3,"productVariantId",targetCatalog.variantId())))
            .andExpect(status().isBadRequest());
        mvc.perform(json(withCsrf(post("/api/me/cart/items/{id}/change-variant",source)),Map.of("targetProductVariantId",targetCatalog.variantId(),"quantity",4)).header("Idempotency-Key","mixed"))
            .andExpect(status().isBadRequest());
        assertThat(quantityInDb(source)).isEqualTo(2);assertThat(records()).isZero();
    }
    @Test void variantRequiresOneValidKey() throws Exception {
        mvc.perform(variant(source,targetCatalog.variantId(),null)).andExpect(status().isBadRequest());
        mvc.perform(variant(source,targetCatalog.variantId(),"one").header("Idempotency-Key","two")).andExpect(status().isBadRequest());
        mvc.perform(variant(source,targetCatalog.variantId(),"invalid,key")).andExpect(status().isBadRequest());
        assertThat(records()).isZero();
    }
    @Test void newVariantKeepsSourceIdentityAndResetsOnlyQuantity() throws Exception {
        Object added=jdbc.queryForObject("select added_at from cart_items where id=?",Object.class,source);
        mvc.perform(variant(source,targetCatalog.variantId(),"switch"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.sourceItemId").value(source))
            .andExpect(jsonPath("$.resultingItemId").value(source)).andExpect(jsonPath("$.merged").value(false));
        assertThat(quantityInDb(source)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select is_selected from cart_items where id=?",Boolean.class,source)).isTrue();
        assertThat(jdbc.queryForObject("select added_at from cart_items where id=?",Object.class,source)).isEqualTo(added);
    }
    @Test void mergeReturnsSurvivingTargetAndReplayWorksAfterSourceDeletion() throws Exception {
        Long target=carts.item(cart,targetCatalog.variantId(),5,false);
        Object added=jdbc.queryForObject("select added_at from cart_items where id=?",Object.class,target);
        MockHttpServletResponse first=mvc.perform(variant(source,targetCatalog.variantId(),"merge"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.sourceItemId").value(source))
            .andExpect(jsonPath("$.resultingItemId").value(target)).andExpect(jsonPath("$.merged").value(true)).andReturn().getResponse();
        assertThat(jdbc.queryForObject("select count(*) from cart_items where id=?",Long.class,source)).isZero();
        assertThat(quantityInDb(target)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select is_selected from cart_items where id=?",Boolean.class,target)).isFalse();
        assertThat(jdbc.queryForObject("select added_at from cart_items where id=?",Object.class,target)).isEqualTo(added);
        mvc.perform(quantity(target,4)).andExpect(status().isOk());
        MockHttpServletResponse replay=mvc.perform(variant(source,targetCatalog.variantId(),"merge")).andExpect(status().isOk()).andReturn().getResponse();
        assertThat(replay.getContentAsByteArray()).isEqualTo(first.getContentAsByteArray());assertThat(quantityInDb(target)).isEqualTo(4);
        mvc.perform(variant(source,targetCatalog.variantId(),"different-command")).andExpect(status().isNotFound());
        assertThat(records()).isEqualTo(1);
    }
    @Test void sameTargetNoOpValidatesExistingQuantityAndCommittedReplaySkipsStockCheck() throws Exception {
        MockHttpServletResponse first=mvc.perform(variant(source,sourceCatalog.variantId(),"noop")).andExpect(status().isOk())
            .andExpect(jsonPath("$.resultingItemId").value(source)).andExpect(jsonPath("$.merged").value(false)).andReturn().getResponse();
        assertThat(quantityInDb(source)).isEqualTo(2);
        jdbc.update("update inventories set on_hand_quantity=reserved_quantity where product_variant_id=?",sourceCatalog.variantId());
        mvc.perform(variant(source,sourceCatalog.variantId(),"fresh-noop")).andExpect(status().isConflict());
        MockHttpServletResponse replay=mvc.perform(variant(source,sourceCatalog.variantId(),"noop")).andExpect(status().isOk()).andReturn().getResponse();
        assertThat(replay.getContentAsByteArray()).isEqualTo(first.getContentAsByteArray());assertThat(records()).isEqualTo(1);
    }
    @Test void failedTargetStockRollsBackClaimAndLeavesCartUnchanged() throws Exception {
        jdbc.update("update inventories set on_hand_quantity=reserved_quantity where product_variant_id=?",targetCatalog.variantId());
        mvc.perform(variant(source,targetCatalog.variantId(),"stock")).andExpect(status().isConflict());
        assertThat(quantityInDb(source)).isEqualTo(2);assertThat(records()).isZero();
        jdbc.update("update inventories set on_hand_quantity=reserved_quantity+10 where product_variant_id=?",targetCatalog.variantId());
        mvc.perform(variant(source,targetCatalog.variantId(),"stock")).andExpect(status().isOk());
    }
    @Test void committedDifferentTargetIsConflictWithoutMutation() throws Exception {
        mvc.perform(variant(source,targetCatalog.variantId(),"mismatch")).andExpect(status().isOk());
        mvc.perform(variant(source,sourceCatalog.variantId(),"mismatch")).andExpect(status().isConflict());
        assertThat(quantityInDb(source)).isEqualTo(1);assertThat(records()).isEqualTo(1);
    }
    @Test void variantPreservesCsrfAndOwnership() throws Exception {
        mvc.perform(json(post("/api/me/cart/items/{id}/change-variant",source),Map.of("targetProductVariantId",targetCatalog.variantId())).header("Idempotency-Key","csrf"))
            .andExpect(status().isForbidden());
        Long other=identities.user(PermissionName.CART_MANAGE);carts.cart(other);
        mvc.perform(withCsrf(post("/api/me/cart/items/{id}/change-variant",source))
            .cookie(accessToken(other)).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of("targetProductVariantId",targetCatalog.variantId()))).header("Idempotency-Key","foreign")).andExpect(status().isNotFound());
        assertThat(records()).isZero();
    }
    private MockHttpServletRequestBuilder quantity(Long id,int q)throws Exception{return json(withCsrf(put("/api/me/cart/items/{id}/quantity",id)),Map.of("quantity",q));}
    private MockHttpServletRequestBuilder variant(Long id,Long target,String key)throws Exception {
        var req=json(withCsrf(post("/api/me/cart/items/{id}/change-variant",id)),Map.of("targetProductVariantId",target));
        return key==null?req:req.header("Idempotency-Key",key);
    }
    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder req,Object body)throws Exception{return req.cookie(accessToken(buyer)).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));}
    private int quantityInDb(Long id){return jdbc.queryForObject("select quantity from cart_items where id=?",Integer.class,id);}
    private long records(){return jdbc.queryForObject("select count(*) from idempotency_records",Long.class);}
}
