package com.example.demo.cart.repository;

import com.example.demo.cart.entity.Cart;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CartRepository extends JpaRepository<Cart, Long> {
    @EntityGraph(
        attributePaths = {
            "cartItems.productVariant.product.shop",
            "cartItems.productVariant.inventory",
            "platformVoucher",
        }
    )
    Optional<Cart> findByUserId(Long userId);

    @EntityGraph(attributePaths = "shopVouchers.shopVoucher.shop")
    Optional<Cart> findWithShopVouchersById(Long cartId);
}
