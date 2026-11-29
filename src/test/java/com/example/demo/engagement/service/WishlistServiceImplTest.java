package com.example.demo.engagement.service;

import static com.example.demo.testdata.catalog.ProductTestData.product;
import static com.example.demo.testdata.common.PaginationTestData.page;
import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static com.example.demo.testdata.engagement.EngagementTestData.wishlistItem;
import static com.example.demo.testdata.user.UserTestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.service.ProductService;
import com.example.demo.engagement.entity.Wishlist;
import com.example.demo.engagement.repository.WishlistRepository;
import com.example.demo.engagement.service.impl.WishlistServiceImpl;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserService;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.Mock;

@ExtendWith(MockitoExtension.class)
class WishlistServiceImplTest {

    @Mock
    WishlistRepository wishlistRepository;

    @Mock
    UserService userService;

    @Mock
    ProductService productService;

    @InjectMocks
    WishlistServiceImpl service;

    @Test
    void getWishlist_shouldPreserveProductOrder() {
        Wishlist entry = wishlistItem();
        Product product = entry.getProduct();
        when(wishlistRepository.findByUserId(1L, pageable())).thenReturn(page(List.of(entry)));
        List<ProductCardResponse> responses = List.of(new ProductCardResponse());
        when(productService.getProductCards(List.of(product))).thenReturn(responses);

        assertThat(service.getWishlist(1L, pageable()).content()).containsExactlyElementsOf(responses);

        verify(userService).getUserEntity(1L);
    }

    @Test
    void addProduct_shouldAssociateOwnerAndAddedTime() {
        User owner = user();
        Product product = product();
        when(userService.getUserEntityForUpdate(1L)).thenReturn(owner);
        when(productService.getProductEntity(3L)).thenReturn(product);
        when(wishlistRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        service.addProduct(1L, 3L);
        ArgumentCaptor<Wishlist> captor = ArgumentCaptor.forClass(Wishlist.class);

        verify(wishlistRepository).save(captor.capture());

        assertThat(captor.getValue().getUser()).isSameAs(owner);
        assertThat(captor.getValue().getProduct()).isSameAs(product);
        assertThat(captor.getValue().getAddedAt()).isNotNull();

        verify(productService).getProductCard(product);
    }

    @Test
    void addProduct_shouldReturnExistingWithoutSavingOrChangingTimestamp() {
        Wishlist existing = wishlistItem();
        Instant originalTime = existing.getAddedAt();
        when(wishlistRepository.findByUserIdAndProductId(1L, 3L)).thenReturn(Optional.of(existing));
        service.addProduct(1L, 3L);
        assertThat(existing.getAddedAt()).isEqualTo(originalTime);
        verify(wishlistRepository, never()).save(any());
        verify(userService).getUserEntityForUpdate(1L);
    }

    @Test
    void removeProduct_shouldRemoveOwnedEntry() {
        Wishlist entry = wishlistItem();
        when(wishlistRepository.findByUserIdAndProductId(1L, 3L)).thenReturn(Optional.of(entry));
        service.removeProduct(1L, 3L);

        verify(wishlistRepository).delete(entry);
    }

    @Test
    void removeProduct_shouldIgnoreMissingEntry() {
        service.removeProduct(1L, 99L);
        verify(wishlistRepository, never()).delete(any());
    }
}
