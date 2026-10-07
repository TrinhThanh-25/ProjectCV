package com.example.demo.catalog.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;

import com.example.demo.catalog.converter.CategoryConverter;
import com.example.demo.catalog.converter.ProductConverter;
import com.example.demo.catalog.converter.ProductVariantConverter;
import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.catalog.dto.response.ProductDetailResponse;
import com.example.demo.catalog.dto.response.ProductVariantResponse;
import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.catalog.repository.ProductRepository;
import com.example.demo.catalog.repository.ProductVariantRepository;
import com.example.demo.engagement.service.EngagementStatisticsService;
import com.example.demo.order.service.OrderService;
import com.example.demo.shop.service.ShopService;
import com.example.demo.shop.enums.ShopStatus;

@Service
public class ProductServiceImpl implements ProductService {
    private final ProductRepository productRepository;
    private final ProductAccessService productAccessService;
    private final ProductVariantRepository productVariantRepository;
    private final EngagementStatisticsService engagementStatisticsService;
    private final OrderService orderService;
    private final ProductConverter productConverter;
    private final CategoryConverter categoryConverter;
    private final ProductVariantConverter productVariantConverter;
    private final ShopService shopService;

    public ProductServiceImpl(
            ProductRepository productRepository,
            ProductAccessService productAccessService,
            ProductVariantRepository productVariantRepository,
            EngagementStatisticsService engagementStatisticsService,
            OrderService orderService,
            ProductConverter productConverter,
            CategoryConverter categoryConverter,
            ProductVariantConverter productVariantConverter,
            ShopService shopService) {
        this.productRepository = productRepository;
        this.productAccessService = productAccessService;
        this.productVariantRepository = productVariantRepository;
        this.engagementStatisticsService = engagementStatisticsService;
        this.orderService = orderService;
        this.productConverter = productConverter;
        this.categoryConverter = categoryConverter;
        this.productVariantConverter = productVariantConverter;
        this.shopService = shopService;
    }

    @Override
    public List<ProductCardResponse> getProducts() {
        List<Product> products = productRepository.findByProductStatusAndShopShopStatus(
                ProductStatus.ACTIVE,
                ShopStatus.ACTIVE
        );
        return products.stream().map(this::toCardResponse).toList();
    }

    @Override
    public ProductDetailResponse getProduct(Long productId) {
        Product product = productAccessService.getRequiredPublicProduct(productId);
        List<ProductVariant> variants = productVariantRepository.findByProductId(productId);

        ProductDetailResponse response = productConverter.toDetailResponse(product);
        setPriceRange(response, variants);
        response.setRating(engagementStatisticsService.getProductRating(productId));
        response.setReviewCount(engagementStatisticsService.getProductReviewCount(productId));
        response.setSoldCount(orderService.getSoldQuantityForProduct(productId));
        response.setAvailableStock(calculateAvailableStock(variants));
        response.setVariants(productVariantConverter.toResponseList(variants));
        response.setCategory(categoryConverter.toResponse(product.getCategory()));
        response.setShop(shopService.getShopSummary(product.getShop()));
        return response;
    }

    @Override
    public List<ProductVariantResponse> getProductVariants(Long productId) {
        productAccessService.getRequiredPublicProduct(productId);
        List<ProductVariant> variants = productVariantRepository.findByProductId(productId);
        return productVariantConverter.toResponseList(variants);
    }

    @Override
    public List<ProductCardResponse> getProductsForShop(Long shopId) {
        List<Product> products = productRepository.findByProductStatusAndShopShopStatusAndShopId(
                ProductStatus.ACTIVE,
                ShopStatus.ACTIVE,
                shopId
        );
        return products.stream().map(this::toCardResponse).toList();
    }

    private ProductCardResponse toCardResponse(Product product) {
        Long productId = product.getId();
        List<ProductVariant> variants = productVariantRepository.findByProductId(productId);
        ProductCardResponse response = productConverter.toCardResponse(product);
        setPriceRange(response, variants);
        response.setSoldCount(orderService.getSoldQuantityForProduct(productId));
        response.setRating(engagementStatisticsService.getProductRating(productId));
        return response;
    }

    private void setPriceRange(ProductCardResponse response, List<ProductVariant> variants) {
        response.setMinPrice(getMinimumPrice(variants));
        response.setMaxPrice(getMaximumPrice(variants));
    }

    private void setPriceRange(ProductDetailResponse response, List<ProductVariant> variants) {
        response.setMinPrice(getMinimumPrice(variants));
        response.setMaxPrice(getMaximumPrice(variants));
    }

    private BigDecimal getMinimumPrice(List<ProductVariant> variants) {
        return variants.stream()
                .map(ProductVariant::getSellingPrice)
                .filter(price -> price != null)
                .min(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);
    }

    private BigDecimal getMaximumPrice(List<ProductVariant> variants) {
        return variants.stream()
                .map(ProductVariant::getSellingPrice)
                .filter(price -> price != null)
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);
    }

    private long calculateAvailableStock(List<ProductVariant> variants) {
        return variants.stream()
                .map(ProductVariant::getInventory)
                .filter(inventory -> inventory != null && inventory.getOnHandQuantity() != null)
                .mapToLong(inventory -> {
                    int reservedQuantity = inventory.getReservedQuantity() == null
                            ? 0
                            : inventory.getReservedQuantity();
                    return Math.max(inventory.getOnHandQuantity() - reservedQuantity, 0);
                })
                .sum();
    }

}
