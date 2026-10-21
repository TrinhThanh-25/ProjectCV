package com.example.demo.cart.repository;

import com.example.demo.cart.entity.CartShopVoucher;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CartShopVoucherRepository extends JpaRepository<CartShopVoucher, Long> {
    Optional<CartShopVoucher> findByCartIdAndShopVoucherId(Long cartId, Long shopVoucherId);
}
