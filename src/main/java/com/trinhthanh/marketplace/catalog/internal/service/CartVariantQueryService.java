package com.trinhthanh.marketplace.catalog.internal.service;

import com.trinhthanh.marketplace.catalog.api.CartVariant;
import com.trinhthanh.marketplace.catalog.api.CatalogApi;
import com.trinhthanh.marketplace.catalog.api.WishlistProduct;
import com.trinhthanh.marketplace.catalog.internal.entity.enums.ProductStatus;
import com.trinhthanh.marketplace.catalog.internal.repository.ProductRepository;
import com.trinhthanh.marketplace.catalog.internal.repository.VariantRepository;
import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Currency;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The answers other modules get about Variants and Products ({@link CatalogApi}): a fixed set of queries each, whatever the batch. */
@Service
class CartVariantQueryService implements CatalogApi {

    private final VariantRepository variants;
    private final ProductRepository products;

    CartVariantQueryService(VariantRepository variants, ProductRepository products) {
        this.variants = variants;
        this.products = products;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, CartVariant> cartVariants(Collection<UUID> variantIds) {
        Map<UUID, CartVariant> found = new HashMap<>();
        if (variantIds.isEmpty()) {
            return found;
        }
        List<Object[]> rows = variants.cartRows(variantIds);
        Map<UUID, List<String>> labels = new HashMap<>();
        for (Object[] row : variants.optionLabels(variantIds)) {
            labels.computeIfAbsent((UUID) row[0], id -> new ArrayList<>()).add((String) row[1]);
        }
        Map<UUID, UUID> firstImages = new HashMap<>();
        for (Object[] row :
                products.firstImages(rows.stream().map(r -> (UUID) r[1]).toList())) {
            firstImages.put((UUID) row[0], (UUID) row[1]);
        }
        for (Object[] row : rows) {
            UUID variantId = (UUID) row[0];
            UUID productId = (UUID) row[1];
            @Nullable UUID ownImage = (UUID) row[8];
            found.put(
                    variantId,
                    new CartVariant(
                            variantId,
                            productId,
                            new ShopId((UUID) row[2]),
                            (String) row[3],
                            (String) row[4],
                            row[5] == ProductStatus.ACTIVE,
                            new Money((BigDecimal) row[6], Currency.getInstance(((String) row[7]).trim())),
                            labels.getOrDefault(variantId, List.of()),
                            ownImage != null ? ownImage : firstImages.get(productId)));
        }
        return found;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, WishlistProduct> wishlistProducts(Collection<UUID> productIds) {
        Map<UUID, WishlistProduct> found = new HashMap<>();
        if (productIds.isEmpty()) {
            return found;
        }
        List<Object[]> rows = products.wishlistRows(productIds);
        Map<UUID, UUID> firstImages = new HashMap<>();
        for (Object[] row : products.firstImages(productIds)) {
            firstImages.put((UUID) row[0], (UUID) row[1]);
        }
        Map<UUID, List<UUID>> variantIds = new HashMap<>();
        Map<UUID, Money> lowest = new HashMap<>();
        Map<UUID, Money> highest = new HashMap<>();
        for (Object[] row : variants.priceRows(productIds)) {
            UUID productId = (UUID) row[0];
            Money price = new Money((BigDecimal) row[2], Currency.getInstance(((String) row[3]).trim()));
            variantIds.computeIfAbsent(productId, id -> new ArrayList<>()).add((UUID) row[1]);
            lowest.merge(productId, price, (a, b) -> b.amount().compareTo(a.amount()) < 0 ? b : a);
            highest.merge(productId, price, (a, b) -> b.amount().compareTo(a.amount()) > 0 ? b : a);
        }
        for (Object[] row : rows) {
            UUID productId = (UUID) row[0];
            found.put(
                    productId,
                    new WishlistProduct(
                            productId,
                            new ShopId((UUID) row[1]),
                            (String) row[2],
                            (String) row[3],
                            row[4] == ProductStatus.ACTIVE,
                            firstImages.get(productId),
                            lowest.get(productId),
                            highest.get(productId),
                            variantIds.getOrDefault(productId, List.of())));
        }
        return found;
    }
}
