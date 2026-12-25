package com.trinhthanh.marketplace.storefront.internal.repository;

import java.math.BigDecimal;
import java.sql.Array;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Reads one visible Product page from {@code storefront}'s own tables: four queries, whatever the Variants. */
@Repository
public class ProductPageRepository {

    /** The Product with its Shop. */
    public record ProductRow(
            UUID id,
            String slug,
            String name,
            @Nullable String description,
            List<UUID> categoryPath,
            List<UUID> imageIds,
            UUID shopId,
            String shopSlug,
            String shopName,
            @Nullable UUID shopLogoImageId,
            @Nullable BigDecimal rating,
            long reviewCount) {

        public ProductRow {
            categoryPath = List.copyOf(categoryPath);
            imageIds = List.copyOf(imageIds);
        }
    }

    /** An Option. */
    public record OptionRow(UUID id, String name) {}

    /** An Option value of the Option {@code optionId}. */
    public record ValueRow(UUID id, UUID optionId, String value) {}

    /** A Variant. */
    public record VariantRow(
            UUID id,
            List<UUID> optionValueIds,
            BigDecimal price,
            String currency,
            @Nullable UUID imageId,
            int available) {

        public VariantRow {
            optionValueIds = List.copyOf(optionValueIds);
        }
    }

    private final JdbcClient jdbc;

    ProductPageRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** The Product with this Slug, only if it is {@code ACTIVE} and so is its Shop (CONTEXT.md: Product). */
    public Optional<ProductRow> visibleBySlug(String slug) {
        return jdbc.sql("""
                        SELECT p.id, p.slug, p.name, p.description, p.category_path, p.image_ids,
                               s.id AS shop_id, s.slug AS shop_slug, s.name AS shop_name, s.logo_image_id,
                               p.rating, p.rating_count
                        FROM storefront_products p
                        JOIN storefront_shops s ON s.id = p.shop_id
                        WHERE p.slug = ? AND p.status = 'ACTIVE' AND s.status = 'ACTIVE'
                        """)
                .param(slug)
                .query((rs, row) -> new ProductRow(
                        rs.getObject("id", UUID.class),
                        rs.getString("slug"),
                        rs.getString("name"),
                        rs.getString("description"),
                        uuids(rs.getArray("category_path")),
                        uuids(rs.getArray("image_ids")),
                        rs.getObject("shop_id", UUID.class),
                        rs.getString("shop_slug"),
                        rs.getString("shop_name"),
                        rs.getObject("logo_image_id", UUID.class),
                        rs.getBigDecimal("rating"),
                        rs.getLong("rating_count")))
                .optional();
    }

    public List<OptionRow> options(UUID productId) {
        return jdbc.sql("SELECT id, name FROM storefront_product_options WHERE product_id = ? ORDER BY position")
                .param(productId)
                .query((rs, row) -> new OptionRow(rs.getObject("id", UUID.class), rs.getString("name")))
                .list();
    }

    public List<ValueRow> values(UUID productId) {
        return jdbc.sql("""
                        SELECT v.id, v.option_id, v.value
                        FROM storefront_product_option_values v
                        JOIN storefront_product_options o ON o.id = v.option_id
                        WHERE o.product_id = ?
                        ORDER BY v.position
                        """)
                .param(productId)
                .query((rs, row) -> new ValueRow(
                        rs.getObject("id", UUID.class), rs.getObject("option_id", UUID.class), rs.getString("value")))
                .list();
    }

    public List<VariantRow> variants(UUID productId) {
        return jdbc.sql("""
                        SELECT v.id, v.option_value_ids, v.price_amount, v.price_currency, v.image_id,
                               COALESCE(st.available, 0) AS available
                        FROM storefront_variants v
                        LEFT JOIN storefront_stocks st ON st.variant_id = v.id
                        WHERE v.product_id = ? ORDER BY v.position
                        """)
                .param(productId)
                .query((rs, row) -> new VariantRow(
                        rs.getObject("id", UUID.class),
                        uuids(rs.getArray("option_value_ids")),
                        rs.getBigDecimal("price_amount"),
                        rs.getString("price_currency"),
                        rs.getObject("image_id", UUID.class),
                        rs.getInt("available")))
                .list();
    }

    private static List<UUID> uuids(Array array) throws SQLException {
        return List.of((UUID[]) array.getArray());
    }
}
