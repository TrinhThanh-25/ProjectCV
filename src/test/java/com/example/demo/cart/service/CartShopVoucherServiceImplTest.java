package com.example.demo.cart.service;

import static com.example.demo.testdata.cart.CartTestData.cart;
import static com.example.demo.testdata.cart.CartTestData.cartWithVouchers;
import static com.example.demo.testdata.cart.CartTestData.emptyCart;
import static com.example.demo.testdata.promotion.VoucherTestData.activeShopVoucher;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.example.demo.cart.entity.Cart;
import com.example.demo.cart.entity.CartShopVoucher;
import com.example.demo.cart.repository.CartShopVoucherRepository;
import com.example.demo.cart.service.impl.CartShopVoucherServiceImpl;
import com.example.demo.promotion.entity.ShopVoucher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CartShopVoucherServiceImplTest {

    @Mock
    CartShopVoucherRepository cartShopVoucherRepository;

    @InjectMocks
    CartShopVoucherServiceImpl service;

    @Test
    void removeExistingShopVoucherForShop_shouldRemoveOnlyMatchingShopSelection() {
        Cart cart = cartWithVouchers();
        CartShopVoucher other = new CartShopVoucher();
        ShopVoucher voucher = activeShopVoucher();
        voucher.getShop().setId(99L);
        other.setCart(cart);
        other.setShopVoucher(voucher);
        cart.getShopVouchers().add(other);
        service.removeExistingShopVoucherForShop(cart, 2L);

        assertThat(cart.getShopVouchers()).containsExactly(other);

        verify(cartShopVoucherRepository).flush();
    }

    @Test
    void removeExistingShopVoucherForShop_shouldIgnoreMissingCollection() {
        Cart cart = emptyCart();
        cart.setShopVouchers(null);
        service.removeExistingShopVoucherForShop(cart, 2L);

        verifyNoInteractions(cartShopVoucherRepository);
    }

    @Test
    void applyShopVoucherToCart_shouldPersistSelectionAndAssociateBothEntities() {
        Cart cart = emptyCart();
        ShopVoucher voucher = activeShopVoucher();
        service.applyShopVoucherToCart(cart, voucher);

        assertThat(cart.getShopVouchers()).hasSize(1);

        CartShopVoucher selection = cart.getShopVouchers().getFirst();

        assertThat(selection.getCart()).isSameAs(cart);
        assertThat(selection.getShopVoucher()).isSameAs(voucher);

        verify(cartShopVoucherRepository).save(selection);
    }
}
