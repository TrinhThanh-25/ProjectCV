package com.example.demo.engagement.service;

import static com.example.demo.testdata.catalog.ProductTestData.product;
import static com.example.demo.testdata.engagement.EngagementTestData.wishlistItem;
import static com.example.demo.testdata.user.UserTestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.service.ProductService;
import com.example.demo.common.exception.BusinessConflictException;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.engagement.entity.Wishlist;
import com.example.demo.engagement.repository.WishlistRepository;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
        when(wishlistRepository.findByUserIdOrderByAddedAtDesc(1L)).thenReturn(List.of(entry));
        List<ProductCardResponse> responses = List.of(new ProductCardResponse());
        when(productService.getProductCards(List.of(product))).thenReturn(responses);

        assertThat(service.getWishlist(1L)).isSameAs(responses);

        verify(userService).getUserEntity(1L);
    }

    @Test
    void addProduct_shouldAssociateOwnerAndAddedTime() {
        User owner = user();
        Product product = product();
        when(userService.getUserEntity(1L)).thenReturn(owner);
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
    void addProduct_shouldRejectDuplicateWithoutSaving() {
        when(wishlistRepository.findByUserIdAndProductId(1L, 3L)).thenReturn(
            Optional.of(wishlistItem())
        );

        assertThrows(BusinessConflictException.class, () -> service.addProduct(1L, 3L));

        verify(wishlistRepository, never()).save(any());
    }

    @Test
    void removeProduct_shouldRemoveOwnedEntry() {
        Wishlist entry = wishlistItem();
        when(wishlistRepository.findByUserIdAndProductId(1L, 3L)).thenReturn(Optional.of(entry));
        service.removeProduct(1L, 3L);

        verify(wishlistRepository).delete(entry);
    }

    @Test
    void removeProduct_shouldRejectMissingEntry() {
        assertThrows(ResourceNotFoundException.class, () -> service.removeProduct(1L, 99L));
    }
}
