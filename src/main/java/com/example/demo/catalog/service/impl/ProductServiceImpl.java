package com.example.demo.catalog.service.impl;

import com.example.demo.catalog.converter.ProductConverter;
import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.catalog.dto.response.ProductDetailResponse;
import com.example.demo.catalog.dto.response.ProductVariantResponse;
import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.catalog.repository.ProductRepository;
import com.example.demo.catalog.service.ProductService;
import com.example.demo.catalog.service.ProductVariantService;
import com.example.demo.common.converter.PageConverter;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.common.response.PageResponse;
import com.example.demo.engagement.repository.RatingStatistics;
import com.example.demo.engagement.service.ReviewStatisticsService;
import com.example.demo.order.service.OrderItemService;
import com.example.demo.shop.enums.ShopStatus;
import com.example.demo.shop.service.ShopService;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
    public PageResponse<ProductCardResponse> getProductsForShop(Long shopId, Pageable pageable) {
        shopService.getShopEntity(shopId);
        Page<Product> products = productRepository.findByProductStatusAndShopShopStatusAndShopId(
            ProductStatus.ACTIVE,
            ShopStatus.ACTIVE,
            shopId,
            pageable
        );
        return toProductPage(products);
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
    public PageResponse<ProductCardResponse> getProducts(Pageable pageable) {
        Page<Product> products = productRepository.findByProductStatusAndShopShopStatus(
            ProductStatus.ACTIVE,
            ShopStatus.ACTIVE,
            pageable
        );
        return toProductPage(products);
    }

    @org.springframework.beans.factory.annotation.Autowired
    private com.example.demo.catalog.repository.query.ProductQueryRepository productQueries;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ProductCardResponse> getProducts(
            Pageable pageable, com.example.demo.catalog.dto.request.ProductFilter filter) {
        return filteredProducts(null, pageable, filter);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ProductCardResponse> getProductsForShop(
            Long shopId,
            Pageable pageable,
            com.example.demo.catalog.dto.request.ProductFilter filter) {
        shopService.getShopEntity(shopId);
        return filteredProducts(shopId, pageable, filter);
    }

    private PageResponse<ProductCardResponse> filteredProducts(
            Long shopId,
            Pageable pageable,
            com.example.demo.catalog.dto.request.ProductFilter filter) {
        var page=productQueries.page(filter,pageable,shopId,null);
        var ids=page.stream().map(com.example.demo.catalog.repository.query.ProductQueryRepository.Row::productId).toList();
        var products=productRepository.findAllById(ids).stream().collect(Collectors.toMap(Product::getId,p->p));
        var cards=getProductCards(ids.stream().map(products::get).toList());
        return PageConverter.toResponse(page,cards);
    }

    private PageResponse<ProductCardResponse> toProductPage(Page<Product> products) {
        Map<Long, ProductCardResponse> cards = getProductCards(products.getContent()).stream()
            .collect(Collectors.toMap(ProductCardResponse::getId, card -> card));
        return PageConverter.toResponse(products.map(product -> cards.get(product.getId())));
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
        List<ProductVariant> variants = product.getVariants();
        RatingStatistics statistics = reviewStatisticsService.getProductStatistics(List.of(productId)).get(productId);
        return productConverter.toDetailResponse(
            product,
            getMinimumPrice(variants),
            getMaximumPrice(variants),
            orderItemService.getSoldQuantityForProduct(productId),
            statistics == null ? 0.0 : statistics.getRating(),
            statistics == null ? 0L : statistics.getCount(),
            calculateAvailableStock(variants),
            variants,
            shopService.getShopSummary(product.getShop())
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductCardResponse> getProductCards(List<Product> products) {
        if (products.isEmpty()) {
            return List.of();
        }
        List<Long> productIds = products.stream().map(Product::getId).distinct().toList();
        // Fetch the image collection only for this bounded set, never in the page query.
        Map<Long, Product> hydrated = productRepository.findWithImagesByIdIn(productIds).stream()
            .collect(Collectors.toMap(Product::getId, product -> product));
        List<Product> preparedProducts = products.stream()
            .map(product -> hydrated.getOrDefault(product.getId(), product)).toList();
        Map<Long, List<ProductVariant>> variantsByProduct = productVariantService
            .getProductVariantEntitiesForProducts(productIds).stream()
            .collect(Collectors.groupingBy(variant -> variant.getProduct().getId()));
        Map<Long, Long> soldCounts = orderItemService.getSoldQuantitiesForProducts(productIds);
        Map<Long, RatingStatistics> ratings = reviewStatisticsService.getProductStatistics(productIds);
        Map<Long, ProductConverter.CardStatistics> statistics = new LinkedHashMap<>();
        for (Long productId : productIds) {
            List<ProductVariant> variants = variantsByProduct.getOrDefault(productId, List.of());
            RatingStatistics rating = ratings.get(productId);
            statistics.put(productId, new ProductConverter.CardStatistics(
                getMinimumPrice(variants),
                getMaximumPrice(variants),
                soldCounts.getOrDefault(productId, 0L),
                rating == null ? 0.0 : rating.getRating()
            ));
        }
        return productConverter.toCardResponseList(preparedProducts, statistics);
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
