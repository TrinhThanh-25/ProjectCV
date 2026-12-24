package com.trinhthanh.marketplace.catalog.internal.repository;

import com.trinhthanh.marketplace.catalog.internal.entity.Variant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** A Product's Variants. */
public interface VariantRepository extends JpaRepository<Variant, UUID> {

    /** The Variant, only if it belongs to the Product: another Product's Variant is as good as missing. */
    Optional<Variant> findByIdAndProductId(UUID id, UUID productId);

    /** In creation order: the IDs are UUIDv7. */
    List<Variant> findByProductIdOrderById(UUID productId);

    long countByProductId(UUID productId);

    boolean existsByProductId(UUID productId);

    /** Whether any Variant picks one of these option values. */
    @Query("select count(v) > 0 from Variant v join v.optionValueIds ov where ov in :valueIds")
    boolean usesAnyValue(@Param("valueIds") Collection<UUID> valueIds);

    /** Each Variant's option value IDs of one Product as {@code [variantId, optionValueId]}, in one query. */
    @Query("select v.id, ov from Variant v join v.optionValueIds ov where v.productId = :productId")
    List<Object[]> optionValueIds(@Param("productId") UUID productId);

    /**
     * The Cart's facts about each Variant and its Product as {@code [variantId, productId, shopId, name, slug,
     * status, priceAmount, priceCurrency, imageId]}.
     */
    @Query("""
            select v.id, p.id, p.shopId, p.name, p.slug, p.status, v.price.amount, v.price.currency, v.imageId
            from Variant v, Product p where p.id = v.productId and v.id in :ids
            """)
    List<Object[]> cartRows(@Param("ids") Collection<UUID> ids);

    /** Each listed Product's Variants as {@code [productId, variantId, priceAmount, priceCurrency]}, in one query. */
    @Query("select v.productId, v.id, v.price.amount, v.price.currency from Variant v where v.productId in :productIds")
    List<Object[]> priceRows(@Param("productIds") Collection<UUID> productIds);

    /** Each Variant's option value labels as {@code [variantId, label]}, ordered by Option position. */
    @Query("""
            select v.id, val.value from Variant v join v.optionValueIds valueId, ProductOption o join o.values val
            where val.id = valueId and v.id in :ids order by o.position
            """)
    List<Object[]> optionLabels(@Param("ids") Collection<UUID> ids);

    /** How many Variants each listed Product has, as {@code [productId, count]}, in one query. */
    @Query("select v.productId, count(v) from Variant v where v.productId in :productIds group by v.productId")
    List<Object[]> countsByProduct(@Param("productIds") Collection<UUID> productIds);
}
