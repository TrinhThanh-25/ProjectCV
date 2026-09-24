package com.example.demo.catalog.repository;

import com.example.demo.catalog.entity.Category;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    Optional<Category> findByProductsId(Long productId);
}
