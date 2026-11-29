package com.example.demo.promotion.repository.query;

import com.example.demo.common.exception.*;
import com.example.demo.promotion.dto.request.VoucherFilter;
import com.example.demo.promotion.exception.*;

import jakarta.persistence.*;

import org.springframework.data.domain.*;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Repository
public class VoucherQueryRepository {
    @PersistenceContext private EntityManager em;

    public record Row(long id, BigDecimal savings) {}

    public Page<Row> page(VoucherFilter f, Pageable p, Long userId, Long shopId, boolean owned) {
        f.validate();
        boolean evaluate =
                Boolean.TRUE.equals(f.getApplicableToCart())
                        || p.getSort().getOrderFor("savings") != null;
        if (evaluate && userId == null)
            throw new org.springframework.security.authentication
                    .InsufficientAuthenticationException("Cart evaluation requires authentication");
        var args = new LinkedHashMap<String, Object>();
        args.put("now", Instant.now());
        if (userId != null) args.put("uid", userId);
        boolean shop = shopId != null;
        if (shop) args.put("shop", shopId);
        String slot = shop ? "SHOP" : "PLATFORM";
        String shopArg = shop ? ":shop" : "cast(null as bigint)";
        if (evaluate) {
            String baselineSql =
                    "select payable,eligible,problem from voucher_read_total(:uid,'"
                            + slot
                            + "',"
                            + shopArg
                            + ",cast(null as bigint),:now)";
            Query baseline = em.createNativeQuery(baselineSql);
            baseline.setParameter("uid", userId).setParameter("now", args.get("now"));
            if (shop) baseline.setParameter("shop", shopId);
            Object[] row = (Object[]) baseline.getSingleResult();
            if (!Boolean.TRUE.equals(row[1])) contextFailure((String) row[2]);
            args.put("baseline", row[0]);
        }
        String from = " from " + (shop ? "shop_vouchers" : "platform_vouchers") + " v";
        if (owned)
            from +=
                    " join user_platform_vouchers a on a.platform_voucher_id=v.id and"
                        + " a.user_id=:uid and a.quantity>0";
        if (shop) from += " join shops s on s.id=v.shop_id";
        if (evaluate)
            from +=
                    " cross join lateral voucher_read_total(:uid,'"
                            + slot
                            + "',"
                            + shopArg
                            + ",v.id,:now) e";
        from += " where (v.valid_until is null or v.valid_until>:now)";
        if (shop)
            from +=
                    " and v.shop_id=:shop and s.shop_status='ACTIVE' and (v.usage_limit is null or"
                        + " v.usage_limit>0)";
        if (f.getAvailability() != null)
            from +=
                    f.getAvailability().equals("active")
                            ? " and (v.valid_from is null or v.valid_from<=:now)"
                            : " and v.valid_from>:now";
        if (f.getDiscountType() != null) {
            from += " and v.discount_type=:kind";
            args.put("kind", f.getDiscountType().name());
        }
        if (evaluate) from += " and e.eligible";
        var map =
                Map.of(
                        "id",
                        "v.id",
                        "platformVoucher.id",
                        "v.id",
                        "title",
                        "v.title",
                        "platformVoucher.title",
                        "v.title",
                        "validFrom",
                        "v.valid_from",
                        "platformVoucher.validFrom",
                        "v.valid_from",
                        "validUntil",
                        "v.valid_until",
                        "platformVoucher.validUntil",
                        "v.valid_until",
                        "discountValue",
                        "v.discount_value",
                        "quantity",
                        "a.quantity");
        var order = new ArrayList<String>();
        boolean savings = p.getSort().getOrderFor("savings") != null;
        for (var o : p.getSort()) {
            if (savings && !o.getProperty().equals("savings") && !o.getProperty().equals("id"))
                throw new BusinessValidationException("Savings requires a single requested sort");
            String key = o.getProperty();
            if (savings && !key.equals("savings")) continue;
            String expression = key.equals("savings") ? "(:baseline-e.payable)" : map.get(key);
            // Shared preparation appends allocation ID; retain it as a root tie-breaker for
            // ordinary user lists.
            if (owned && key.equals("id")) expression = "a.id";
            if (expression == null)
                throw new BusinessValidationException("Unsupported sort: " + key);
            order.add(
                    expression
                            + (o.isAscending() ? " asc" : " desc")
                            + (key.endsWith("validUntil") ? " nulls last" : ""));
        }
        if (savings) order.add("v.id asc");
        else if (order.isEmpty()) order.add("v.id desc");
        String amount = evaluate ? "(:baseline-e.payable)" : "cast(null as numeric)";
        Query q =
                em.createNativeQuery(
                        "select v.id,"
                                + amount
                                + from
                                + " order by "
                                + String.join(",", order)
                                + " offset :pageOffset limit :pageSize");
        for (var a : args.entrySet())
            if (q.getParameters().stream().anyMatch(x -> a.getKey().equals(x.getName())))
                q.setParameter(a.getKey(), a.getValue());
        q.setParameter("pageOffset", p.getOffset()).setParameter("pageSize", p.getPageSize());
        @SuppressWarnings("unchecked")
        List<Object[]> rows = q.getResultList();
        Query count = em.createNativeQuery("select count(*)" + from);
        for (var a : args.entrySet())
            if (count.getParameters().stream().anyMatch(x -> a.getKey().equals(x.getName())))
                count.setParameter(a.getKey(), a.getValue());
        return new PageImpl<>(
                rows.stream()
                        .map(x -> new Row(((Number) x[0]).longValue(), (BigDecimal) x[1]))
                        .toList(),
                p,
                ((Number) count.getSingleResult()).longValue());
    }

    private void contextFailure(String problem) {
        switch (problem) {
            case "EMPTY_CART" ->
                    throw new BusinessValidationException("Cart must contain selected items");
            case "INACTIVE" -> throw new VoucherInactiveException("Retained voucher is not active");
            case "QUOTA" ->
                    throw new VoucherQuotaExceededException("Retained voucher quota exceeded");
            case "ALLOCATION" ->
                    throw new ResourceNotFoundException("User platform voucher not found");
            case "INACTIVE_ITEM" ->
                    throw new ResourceNotFoundException("Product variant not found");
            case "INVALID_PRICE" ->
                    throw new com.example.demo.catalog.exception.InvalidProductPriceException(
                            "Product variant price is invalid");
            case "STOCK" ->
                    throw new com.example.demo.catalog.exception.InsufficientStockException(
                            "Quantity exceeds available stock");
            default ->
                    throw new VoucherNotApplicableException(
                            "Retained voucher does not discount this checkout");
        }
    }
}
