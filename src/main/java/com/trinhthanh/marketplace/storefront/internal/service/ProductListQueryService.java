package com.trinhthanh.marketplace.storefront.internal.service;

import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shared.paging.KeysetPage;
import com.trinhthanh.marketplace.shared.paging.KeysetPageRequest;
import com.trinhthanh.marketplace.storefront.internal.repository.ProductListRepository;
import com.trinhthanh.marketplace.storefront.internal.repository.ProductListRepository.CardRow;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The public Product list. The cursor has already been checked against the sort by the caller. */
@Service
public class ProductListQueryService {

    private final ProductListRepository lists;

    ProductListQueryService(ProductListRepository lists) {
        this.lists = lists;
    }

    @Transactional(readOnly = true)
    public KeysetPage<ProductCardView> list(ProductListFilter filter, KeysetPageRequest page) {
        ProductCursor after = page.cursor() == null ? null : ProductCursor.decode(page.cursor(), filter.sort());
        // One row more than the page tells whether another page follows.
        List<CardRow> rows = lists.page(new ProductListRepository.Query(
                filter.category(),
                filter.minPrice(),
                filter.maxPrice(),
                filter.shopSlug(),
                filter.inStockOnly(),
                ProductListRepository.Order.valueOf(filter.sort().name()),
                after == null ? null : after.key(),
                after == null ? null : after.id(),
                page.size() + 1));
        boolean more = rows.size() > page.size();
        List<CardRow> shown = more ? rows.subList(0, page.size()) : rows;
        String next = null;
        if (more) {
            CardRow last = shown.getLast();
            String key = switch (filter.sort()) {
                case NEWEST -> last.firstPublishedAt().toString();
                case RATING_DESC -> {
                    BigDecimal rating = last.rating();
                    yield (rating == null ? "-" : rating.toPlainString()) + "/" + last.firstPublishedAt();
                }
                default -> last.minPrice().toPlainString();
            };
            next = new ProductCursor(filter.sort(), key, last.id()).encode();
        }
        return new KeysetPage<>(
                shown.stream()
                        .map(r -> new ProductCardView(
                                r.id(),
                                r.slug(),
                                r.name(),
                                r.imageId(),
                                Money.of(r.minPrice().toPlainString(), r.currency()),
                                Money.of(r.maxPrice().toPlainString(), r.currency()),
                                r.inStock(),
                                r.shopId(),
                                r.shopSlug(),
                                r.shopName(),
                                r.rating(),
                                r.reviewCount()))
                        .toList(),
                next);
    }
}
