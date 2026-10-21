package com.example.demo.catalog.service;

import com.example.demo.catalog.converter.ProductConverter;
import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.catalog.dto.response.ProductDetailResponse;
import com.example.demo.catalog.dto.response.ProductVariantResponse;
import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.catalog.repository.ProductRepository;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.engagement.service.ReviewStatisticsService;
import com.example.demo.order.service.OrderItemService;
import com.example.demo.shop.enums.ShopStatus;
import com.example.demo.shop.service.ShopService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final ProductVariantService productVariantService;
    private final ReviewStatisticsService reviewStatisticsService;
    private final OrderItemService orderItemService;
    private final ProductConverter productConverter;
    private final ShopService shopService;

    public ProductServiceImpl(
        ProductRepository productRepository,
        ProductVariantService productVariantService,
        ReviewStatisticsService reviewStatisticsService,
        OrderItemService orderItemService,
        ProductConverter productConverter,
        ShopService shopService
    ) {
        this.productRepository = productRepository;
        this.productVariantService = productVariantService;
        this.reviewStatisticsService = reviewStatisticsService;
        this.orderItemService = orderItemService;
        this.productConverter = productConverter;
        this.shopService = shopService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductCardResponse> getProductsForShop(Long shopId) {
        shopService.getShopEntity(shopId);
        List<Product> products = productRepository.findByProductStatusAndShopShopStatusAndShopId(
            ProductStatus.ACTIVE,
            ShopStatus.ACTIVE,
            shopId
        );
        return getProductCards(products);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductCardResponse getProductCard(Product product) {
        return getProductCards(List.of(product)).getFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public Product getProductEntity(Long productId) {
        return getProductEntity(
            productRepository.findByIdAndProductStatusAndShopShopStatus(
                productId,
                ProductStatus.ACTIVE,
                ShopStatus.ACTIVE
            )
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductCardResponse> getProducts() {
        List<Product> products = productRepository.findByProductStatusAndShopShopStatus(
            ProductStatus.ACTIVE,
            ShopStatus.ACTIVE
        );
        return getProductCards(products);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductDetailResponse getProduct(Long productId) {
        Product product = getProductEntity(
            productRepository.findDetailByIdAndProductStatusAndShopShopStatus(
                productId,
                ProductStatus.ACTIVE,
                ShopStatus.ACTIVE
            )
        );
        List<ProductVariant> variants = productVariantService.getProductVariantsEntity(productId);
        return productConverter.toDetailResponse(
            product,
            getMinimumPrice(variants),
            getMaximumPrice(variants),
            orderItemService.getSoldQuantityForProduct(productId),
            reviewStatisticsService.getProductRating(productId),
            reviewStatisticsService.getProductReviewCount(productId),
            calculateAvailableStock(variants),
            variants,
            shopService.getShopSummary(product.getShop())
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductCardResponse> getProductCards(List<Product> products) {
        return productConverter.toCardResponseList(products, product -> {
            List<ProductVariant> variants = productVariantService.getProductVariantsEntity(
                product.getId()
            );
            return new ProductConverter.CardStatistics(
                getMinimumPrice(variants),
                getMaximumPrice(variants),
                orderItemService.getSoldQuantityForProduct(product.getId()),
                reviewStatisticsService.getProductRating(product.getId())
            );
        });
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductVariantResponse> getProductVariants(Long productId) {
        getProductEntity(productId);
        return productVariantService.getProductVariants(productId);
    }

    private BigDecimal getMinimumPrice(List<ProductVariant> variants) {
        return variants
            .stream()
            .map(ProductVariant::getSellingPrice)
            .filter(price -> price != null)
            .min(BigDecimal::compareTo)
            .orElse(BigDecimal.ZERO);
    }

    private BigDecimal getMaximumPrice(List<ProductVariant> variants) {
        return variants
            .stream()
            .map(ProductVariant::getSellingPrice)
            .filter(price -> price != null)
            .max(BigDecimal::compareTo)
            .orElse(BigDecimal.ZERO);
    }

    private long calculateAvailableStock(List<ProductVariant> variants) {
        return variants.stream().mapToLong(productVariantService::getAvailableStock).sum();
    }

    private Product getProductEntity(Optional<Product> product) {
        return product.orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    }
}
