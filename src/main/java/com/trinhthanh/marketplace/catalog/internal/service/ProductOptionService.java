package com.trinhthanh.marketplace.catalog.internal.service;

import com.trinhthanh.marketplace.catalog.exception.CatalogErrorCode;
import com.trinhthanh.marketplace.catalog.internal.entity.Product;
import com.trinhthanh.marketplace.catalog.internal.entity.ProductOption;
import com.trinhthanh.marketplace.catalog.internal.repository.ProductOptionRepository;
import com.trinhthanh.marketplace.catalog.internal.repository.VariantRepository;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Adding Options to a Seller's Product. Each call is one transaction that locks the Product row first. */
@Service
public class ProductOptionService {

    private static final Logger log = LoggerFactory.getLogger(ProductOptionService.class);
    static final int MAX_OPTIONS = 3;

    private final ProductLocks locks;
    private final ProductOptionRepository options;
    private final VariantRepository variants;

    ProductOptionService(ProductLocks locks, ProductOptionRepository options, VariantRepository variants) {
        this.locks = locks;
        this.options = options;
        this.variants = variants;
    }

    /** Adds an Option with its values, unless the Product has a Variant or already has three Options. */
    @Transactional
    public OptionView create(UserId caller, UUID productId, String name, List<String> values) {
        Product product = locks.lock(caller, productId);
        if (variants.existsByProductId(product.getId())) {
            throw new DomainException(CatalogErrorCode.CATALOG_OPTIONS_LOCKED);
        }
        long count = options.countByProductId(product.getId());
        if (count >= MAX_OPTIONS) {
            throw new DomainException(CatalogErrorCode.CATALOG_LIMIT_EXCEEDED);
        }
        ProductOption option = options.saveAndFlush(ProductOption.create(product.getId(), name, (int) count, values));
        log.info("Option {} added to Product {}", option.getId(), product.getId());
        return OptionView.from(option);
    }
}
