package com.example.demo.catalog.service;

import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.catalog.repository.ProductRepository;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.shop.enums.ShopStatus;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class ProductAccessService {
    private final ProductRepository productRepository;

    public ProductAccessService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public Optional<Product> findPublicProduct(Long productId) {
        return productRepository.findByIdAndProductStatusAndShopShopStatus(
                productId,
                ProductStatus.ACTIVE,
                ShopStatus.ACTIVE
        );
    }

    public Product getRequiredPublicProduct(Long productId) {
        return findPublicProduct(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    }

    public long countPublicProductsForShop(Long shopId) {
        return productRepository.countByShopIdAndProductStatusAndShopShopStatus(
                shopId,
                ProductStatus.ACTIVE,
                ShopStatus.ACTIVE
        );
    }
}
