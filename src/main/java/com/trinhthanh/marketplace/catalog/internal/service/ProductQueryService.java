package com.trinhthanh.marketplace.catalog.internal.service;

import com.trinhthanh.marketplace.catalog.exception.CatalogErrorCode;
import com.trinhthanh.marketplace.catalog.internal.entity.Product;
import com.trinhthanh.marketplace.catalog.internal.entity.enums.ProductStatus;
import com.trinhthanh.marketplace.catalog.internal.repository.ProductRepository;
import com.trinhthanh.marketplace.catalog.internal.repository.VariantRepository;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shared.paging.OffsetPage;
import com.trinhthanh.marketplace.shared.paging.OffsetPageRequest;
import com.trinhthanh.marketplace.shop.api.ShopApi;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads of the Seller's own Products. A constant number of queries, whatever the page or the Product. */
@Service
public class ProductQueryService {

    private final ProductRepository products;
    private final ShopApi shops;
    private final ProductViews views;
    private final VariantRepository variants;

    ProductQueryService(ProductRepository products, ShopApi shops, ProductViews views, VariantRepository variants) {
        this.products = products;
        this.shops = shops;
        this.views = views;
        this.variants = variants;
    }

    @Transactional(readOnly = true)
    public ProductView get(UserId caller, UUID productId) {
        UUID shopId = shops.sellerShop(caller).id().value();
        return products.findByIdAndShopId(productId, shopId)
                .map(views::of)
                .orElseThrow(() -> new ResourceNotFoundException(
                        CatalogErrorCode.CATALOG_PRODUCT_NOT_FOUND,
                        CatalogErrorCode.CATALOG_PRODUCT_NOT_FOUND.description()));
    }

    /** One page of the caller's Products by creation time, newest first unless {@code ascending}. */
    @Transactional(readOnly = true)
    public OffsetPage<ProductSummary> list(
            UserId caller, boolean ascending, @Nullable String status, @Nullable String name, OffsetPageRequest page) {
        UUID shopId = shops.sellerShop(caller).id().value();
        Sort.Direction direction = ascending ? Sort.Direction.ASC : Sort.Direction.DESC;
        Page<Product> found = products.search(
                shopId,
                status == null ? null : ProductStatus.valueOf(status),
                name,
                PageRequest.of(
                        page.page(),
                        page.size(),
                        Sort.by(direction, "createdAt").and(Sort.by(direction, "id"))));
        Map<UUID, UUID> firstImages = new HashMap<>();
        Map<UUID, Integer> variantCounts = new HashMap<>();
        if (found.hasContent()) {
            List<UUID> ids = found.map(Product::getId).getContent();
            for (Object[] row : products.firstImages(ids)) {
                firstImages.put((UUID) row[0], (UUID) row[1]);
            }
            for (Object[] row : variants.countsByProduct(ids)) {
                variantCounts.put((UUID) row[0], ((Number) row[1]).intValue());
            }
        }
        List<ProductSummary> content = found.stream()
                .map(p -> new ProductSummary(
                        p.getId(),
                        p.getName(),
                        p.getStatus().name(),
                        firstImages.get(p.getId()),
                        variantCounts.getOrDefault(p.getId(), 0),
                        p.getCreatedAt(),
                        p.getFirstPublishedAt()))
                .toList();
        return OffsetPage.of(content, page, found.getTotalElements());
    }
}
