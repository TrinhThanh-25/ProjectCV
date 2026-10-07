package com.example.demo.cart.repository;

import com.example.demo.cart.entity.CartItem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {
    Optional<CartItem> findByCartUserIdAndId(Long userId, Long itemId);

    List<CartItem> findByCartUserId(Long userId);

    Optional<CartItem> findByCartUserIdAndProductVariantId(Long userId, Long productVariantId);

    List<CartItem> findByCartUserIdAndProductVariantProductShopId(Long userId, Long shopId);
}
