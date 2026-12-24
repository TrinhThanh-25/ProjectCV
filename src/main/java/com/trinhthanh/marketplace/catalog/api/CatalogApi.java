package com.trinhthanh.marketplace.catalog.api;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** What other modules may ask of {@code catalog} synchronously. */
public interface CatalogApi {

    /** The Cart's view of each listed Variant, in one fixed set of queries. An unknown ID is absent from the map. */
    Map<UUID, CartVariant> cartVariants(Collection<UUID> variantIds);

    /** The Wishlist's view of each listed Product, in one fixed set of queries. An unknown ID is absent from the map. */
    Map<UUID, WishlistProduct> wishlistProducts(Collection<UUID> productIds);
}
