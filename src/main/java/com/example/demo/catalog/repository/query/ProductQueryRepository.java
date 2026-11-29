package com.example.demo.catalog.repository.query;

import com.example.demo.catalog.dto.request.ProductFilter;

import jakarta.persistence.*;

import org.springframework.data.domain.*;
import org.springframework.stereotype.Repository;

import java.util.*;

/** Independent correlated aggregates prevent multiplication across variants, sales and reviews. */
@Repository
public class ProductQueryRepository {
    @PersistenceContext private EntityManager em;

    public record Row(long productId, long rootId) {}

    public Page<Row> page(ProductFilter f, Pageable pageable, Long shopId, Long wishlistUserId) {
        f.validate();
        var args = new LinkedHashMap<String, Object>();
        String variants =
                "v.product_id=p.id and v.selling_price is not null and v.selling_price>=0";
        if (f.getMinPrice() != null) {
            variants += " and v.selling_price>=:minPrice";
            args.put("minPrice", f.getMinPrice());
        }
        if (f.getMaxPrice() != null) {
            variants += " and v.selling_price<=:maxPrice";
            args.put("maxPrice", f.getMaxPrice());
        }
        if (Boolean.TRUE.equals(f.getInStock()))
            variants +=
                    " and exists(select 1 from inventories i where i.product_variant_id=v.id and"
                        + " greatest(i.on_hand_quantity-coalesce(i.reserved_quantity,0),0)>0)";
        String price =
                "(select min(v.selling_price) from product_variants v where " + variants + ")";
        String rating =
                "(select avg(r.rating) from reviews r join order_items oi on oi.id=r.order_item_id"
                    + " join product_variants rv on rv.id=oi.product_variant_id where"
                    + " rv.product_id=p.id)";
        String reviews =
                "(select count(*) from reviews r join order_items oi on oi.id=r.order_item_id join"
                    + " product_variants rv on rv.id=oi.product_variant_id where"
                    + " rv.product_id=p.id)";
        String sales =
                "coalesce((select sum(oi.quantity) from order_items oi join orders o on"
                    + " o.id=oi.order_id join product_variants sv on sv.id=oi.product_variant_id"
                    + " where sv.product_id=p.id and o.order_status='COMPLETED'),0)";
        boolean wish = wishlistUserId != null;
        String from =
                wish
                        ? " from wishlist w join products p on p.id=w.product_id join shops s on"
                              + " s.id=p.shop_id where w.user_id=:userId"
                        : " from products p join shops s on s.id=p.shop_id where"
                              + " p.product_status='ACTIVE' and s.shop_status='ACTIVE'";
        if (wish) args.put("userId", wishlistUserId);
        if (shopId != null) {
            from += " and p.shop_id=:shopId";
            args.put("shopId", shopId);
        }
        if (f.getMinPrice() != null
                || f.getMaxPrice() != null
                || Boolean.TRUE.equals(f.getInStock()))
            from += " and exists(select 1 from product_variants v where " + variants + ")";
        if (f.getMinRating() != null) {
            from += " and " + rating + ">=:minRating";
            args.put("minRating", f.getMinRating());
        }
        var aliases = new HashMap<String, String>();
        aliases.put("id", wish ? "w.id" : "p.id");
        aliases.put("product.id", "p.id");
        aliases.put("productName", "p.product_name");
        aliases.put("product.productName", "p.product_name");
        aliases.put("addedAt", "w.added_at");
        aliases.put("price", price);
        aliases.put("rating", rating);
        aliases.put("reviewCount", reviews);
        aliases.put("soldCount", sales);
        aliases.put("firstPublishedAt", "p.first_published_at");
        var order = new ArrayList<String>();
        var used = new HashSet<String>();
        boolean ratingSort = pageable.getSort().getOrderFor("rating") != null;
        for (var o : pageable.getSort()) {
            String key = o.getProperty();
            if (ratingSort && key.equals("reviewCount")) {
                if (o.isAscending())
                    throw new com.example.demo.common.exception.BusinessValidationException(
                            "Rating requires reviewCount DESC");
                continue;
            }
            if (!used.add(key)) continue;
            String expression = aliases.get(key);
            if (expression == null)
                throw new com.example.demo.common.exception.BusinessValidationException(
                        "Unsupported sort: " + key);
            order.add(
                    expression
                            + (o.isAscending() ? " asc" : " desc")
                            + ((key.equals("price")
                                            || key.equals("rating")
                                            || key.equals("firstPublishedAt"))
                                    ? " nulls last"
                                    : ""));
            if (key.equals("rating")) {
                order.add(reviews + " desc");
                used.add("reviewCount");
            }
        }
        // Newest's explicit tie-breaker overrides the shared default unless the client requested an
        // ID.
        if (pageable.getSort().getOrderFor("firstPublishedAt") != null
                && pageable.getSort().getOrderFor("id") == null)
            order.add((wish ? "w.id" : "p.id") + " desc");
        if (order.isEmpty()) order.add((wish ? "w.id" : "p.id") + " desc");
        String sql =
                "select p.id,"
                        + (wish ? "w.id" : "p.id")
                        + from
                        + " order by "
                        + String.join(",", order);
        Query query = em.createNativeQuery(sql + " offset :pageOffset limit :pageSize");
        args.forEach(query::setParameter);
        query.setParameter("pageOffset", pageable.getOffset())
                .setParameter("pageSize", pageable.getPageSize());
        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        Query count = em.createNativeQuery("select count(*)" + from);
        args.forEach(count::setParameter);
        return new PageImpl<>(
                rows.stream()
                        .map(x -> new Row(((Number) x[0]).longValue(), ((Number) x[1]).longValue()))
                        .toList(),
                pageable,
                ((Number) count.getSingleResult()).longValue());
    }
}
