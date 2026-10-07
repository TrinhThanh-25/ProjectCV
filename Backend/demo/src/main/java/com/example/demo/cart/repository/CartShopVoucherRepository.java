package com.example.demo.cart.repository;

import com.example.demo.cart.entity.CartShopVoucher;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CartShopVoucherRepository extends JpaRepository<CartShopVoucher, Long> {
    List<CartShopVoucher> findByCartId(Long cartId);

    Optional<CartShopVoucher> findByCartIdAndShopVoucherShopId(Long cartId, Long shopId);
}
