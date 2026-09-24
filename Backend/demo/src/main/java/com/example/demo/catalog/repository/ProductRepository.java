package com.example.demo.catalog.repository;

import com.example.demo.catalog.entity.Product;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {
    List<Product> findByShopId(Long shopId);

    long countByShopId(Long shopId);

    List<Product> findByShopOwnerId(Long userId);

    Optional<Product> findByShopOwnerIdAndId(Long userId, Long productId);
}
