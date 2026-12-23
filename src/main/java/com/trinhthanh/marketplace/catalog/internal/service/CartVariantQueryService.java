package com.trinhthanh.marketplace.catalog.internal.service;

import com.trinhthanh.marketplace.catalog.api.CartVariant;
import com.trinhthanh.marketplace.catalog.api.CatalogApi;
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

/** The answer other modules get about Variants ({@link CatalogApi}): three queries, whatever the number of Variants. */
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
}
