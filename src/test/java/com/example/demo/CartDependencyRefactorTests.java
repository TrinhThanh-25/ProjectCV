package com.example.demo;

import com.example.demo.cart.converter.CartConverter;
import com.example.demo.cart.converter.CartItemConverter;
import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.dto.request.CartPlatformVoucherRequest;
import com.example.demo.cart.entity.Cart;
import com.example.demo.cart.entity.CartItem;
import com.example.demo.cart.repository.CartItemRepository;
import com.example.demo.cart.repository.CartRepository;
import com.example.demo.cart.repository.CartShopVoucherRepository;
import com.example.demo.cart.service.CartServiceImpl;
import com.example.demo.catalog.entity.Inventory;
import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.catalog.repository.ProductVariantRepository;
import com.example.demo.catalog.service.ProductVariantService;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.promotion.converter.PlatformVoucherConverter;
import com.example.demo.promotion.converter.ShopVoucherConverter;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import com.example.demo.promotion.enums.DiscountType;
import com.example.demo.promotion.repository.PlatformVoucherRepository;
import com.example.demo.promotion.repository.ShopVoucherRepository;
import com.example.demo.promotion.repository.UserPlatformVoucherRepository;
import com.example.demo.promotion.service.VoucherServiceImpl;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.enums.ShopStatus;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserAccountService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CartDependencyRefactorTests {
    private final CartRepository carts = mock(CartRepository.class);
    private final CartItemRepository items = mock(CartItemRepository.class);
    private final CartShopVoucherRepository selections = mock(CartShopVoucherRepository.class);
    private final ProductVariantRepository variants = mock(ProductVariantRepository.class);
    private final UserPlatformVoucherRepository allocations = mock(UserPlatformVoucherRepository.class);
    private final ShopVoucherRepository shopVouchers = mock(ShopVoucherRepository.class);
    private final ProductVariantService catalog = new ProductVariantService(variants);
    private final VoucherServiceImpl promotion = new VoucherServiceImpl(
            mock(PlatformVoucherRepository.class), allocations, shopVouchers,
            new PlatformVoucherConverter(), new ShopVoucherConverter()
    );
    private final CartServiceImpl service = new CartServiceImpl(
            carts, items, selections, catalog, promotion, mock(UserAccountService.class),
            new CartConverter(), new CartItemConverter()
    );
    private final ProductVariant variant = new ProductVariant();
    private final Cart cart = new Cart();
    private final CartItem item = new CartItem();

    @BeforeEach
    void setup() {
        User user = new User();
        user.setId(1L);
        Shop shop = new Shop();
        shop.setId(2L);
        shop.setShopStatus(ShopStatus.ACTIVE);
        Product product = new Product();
        product.setId(3L);
        product.setShop(shop);
        product.setProductStatus(ProductStatus.ACTIVE);
        Inventory inventory = new Inventory();
        inventory.setOnHandQuantity(10);
        inventory.setReservedQuantity(2);
        variant.setId(4L);
        variant.setProduct(product);
        variant.setInventory(inventory);
        variant.setSellingPrice(new BigDecimal("100.00"));
        cart.setId(5L);
        cart.setUser(user);
        item.setId(6L);
        item.setCart(cart);
        item.setProductVariant(variant);
        item.setQuantity(2);
        item.setIsSelected(true);
        when(carts.findByUserId(1L)).thenReturn(Optional.of(cart));
        when(items.findByCartUserId(1L)).thenReturn(List.of(item));
        when(items.findByCartUserIdAndId(1L, 6L)).thenReturn(Optional.of(item));
        when(items.findByCartUserIdAndProductVariantId(1L, 4L)).thenReturn(Optional.of(item));
        when(variants.findByIdAndProductProductStatusAndProductShopShopStatus(
                4L, ProductStatus.ACTIVE, ShopStatus.ACTIVE
        )).thenReturn(Optional.of(variant));
    }

    @Test
    void updatingQuantityStillRecalculatesCartTotal() {
        CartItemRequest request = new CartItemRequest();
        request.setProductVariantId(4L);
        request.setQuantity(3);
        var response = service.updateCartItem(1L, 6L, request);
        assertEquals(new BigDecimal("300.00"), response.getTotalPrice());
        assertEquals(3, item.getQuantity());
        verify(items).save(item);
    }

    @Test
    void addingToExistingVariantChecksMergedQuantityAgainstStock() {
        CartItemRequest request = new CartItemRequest();
        request.setProductVariantId(4L);
        request.setQuantity(7);
        assertEquals("Quantity exceeds available stock", assertThrows(IllegalArgumentException.class,
                () -> service.addCartItem(1L, request)).getMessage());
        verify(items, never()).save(any());
        assertEquals(2, item.getQuantity());
    }

    @Test
    void nonPublicVariantStillCannotBeAdded() {
        when(variants.findByIdAndProductProductStatusAndProductShopShopStatus(
                4L, ProductStatus.ACTIVE, ShopStatus.ACTIVE
        )).thenReturn(Optional.empty());
        CartItemRequest request = new CartItemRequest();
        request.setProductVariantId(4L);
        request.setQuantity(1);
        assertThrows(ResourceNotFoundException.class, () -> service.addCartItem(1L, request));
        verify(items, never()).save(any());
    }

    @Test
    void platformVoucherStillUsesAllocationAndRecalculatesTotal() {
        PlatformVoucher voucher = platformVoucher(1);
        var response = service.applyPlatformVoucher(1L, voucherRequest());
        assertSame(voucher, cart.getPlatformVoucher());
        assertEquals(new BigDecimal("20.00"), response.getPlatformDiscountTotal());
        assertEquals(new BigDecimal("180.00"), response.getTotalPrice());
        verify(carts).save(cart);
    }

    @Test
    void exhaustedAllocationCannotBeApplied() {
        platformVoucher(0);
        assertEquals("Platform voucher has no remaining usage", assertThrows(IllegalArgumentException.class,
                () -> service.applyPlatformVoucher(1L, voucherRequest())).getMessage());
        verify(carts, never()).save(any());
    }

    @Test
    void platformMinimumSpendRemainsAnErrorBeforeSavingSelection() {
        platformVoucher(1).setMinimumSpend(new BigDecimal("250"));
        assertEquals("Cart does not meet platform voucher minimum spend", assertThrows(IllegalArgumentException.class,
                () -> service.applyPlatformVoucher(1L, voucherRequest())).getMessage());
        assertNull(cart.getPlatformVoucher());
        verify(carts, never()).save(any());
    }

    @Test
    void expiryAndDiscountCapRetainTheirExistingMeaning() {
        ShopVoucher voucher = new ShopVoucher();
        voucher.setDiscountType(DiscountType.PERCENTAGE);
        voucher.setDiscountValue(new BigDecimal("12.345"));
        voucher.setMaximumDiscount(new BigDecimal("10.00"));
        assertEquals(new BigDecimal("10.00"), promotion.calculateDiscount(voucher, new BigDecimal("100")));
        voucher.setMaximumDiscount(null);
        assertEquals(new BigDecimal("12.35"), promotion.calculateDiscount(voucher, new BigDecimal("100")));
        voucher.setValidUntil(LocalDateTime.now().minusDays(1));
        assertEquals(BigDecimal.ZERO, promotion.calculateDiscount(voucher, new BigDecimal("100")));
    }

    private PlatformVoucher platformVoucher(int quantity) {
        PlatformVoucher voucher = new PlatformVoucher();
        voucher.setId(7L);
        voucher.setDiscountType(DiscountType.PERCENTAGE);
        voucher.setDiscountValue(new BigDecimal("10"));
        UserPlatformVoucher allocation = new UserPlatformVoucher();
        allocation.setPlatformVoucher(voucher);
        allocation.setQuantity(quantity);
        when(allocations.findByUserIdAndPlatformVoucherId(1L, 7L)).thenReturn(Optional.of(allocation));
        return voucher;
    }

    private CartPlatformVoucherRequest voucherRequest() {
        CartPlatformVoucherRequest request = new CartPlatformVoucherRequest();
        request.setPlatformVoucherId(7L);
        return request;
    }
}
