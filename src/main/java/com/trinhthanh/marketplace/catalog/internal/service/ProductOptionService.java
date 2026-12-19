package com.trinhthanh.marketplace.catalog.internal.service;

import com.trinhthanh.marketplace.catalog.exception.CatalogErrorCode;
import com.trinhthanh.marketplace.catalog.internal.entity.Product;
import com.trinhthanh.marketplace.catalog.internal.entity.ProductOption;
import com.trinhthanh.marketplace.catalog.internal.entity.ProductOptionValue;
import com.trinhthanh.marketplace.catalog.internal.repository.ProductOptionRepository;
import com.trinhthanh.marketplace.catalog.internal.repository.VariantRepository;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.platform.exception.PlatformErrorCode;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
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
        // The Product row is locked, so no other Option of this Product is written between this check and the insert.
        if (options.existsByProductIdAndNameIgnoreCase(product.getId(), name)) {
            throw new DomainException(CatalogErrorCode.CATALOG_OPTION_NAME_TAKEN);
        }
        long count = options.countByProductId(product.getId());
        if (count >= MAX_OPTIONS) {
            throw new DomainException(CatalogErrorCode.CATALOG_LIMIT_EXCEEDED);
        }
        ProductOption option = options.saveAndFlush(ProductOption.create(product.getId(), name, (int) count, values));
        log.info("Option {} added to Product {}", option.getId(), product.getId());
        return OptionView.from(option);
    }

    /** Renames the Option and replaces its values as a whole, unless that drops a value a Variant uses. */
    @Transactional
    public OptionView replace(UserId caller, UUID productId, UUID optionId, String name, List<OptionValueEdit> edits) {
        Product product = locks.lock(caller, productId);
        ProductOption option =
                options.findByIdAndProductId(optionId, product.getId()).orElseThrow(ProductLocks::notFound);
        if (options.existsByProductIdAndNameIgnoreCaseAndIdNot(product.getId(), name, optionId)) {
            throw new DomainException(CatalogErrorCode.CATALOG_OPTION_NAME_TAKEN);
        }
        Set<UUID> existing =
                option.getValues().stream().map(ProductOptionValue::getId).collect(Collectors.toSet());
        Set<UUID> kept = new HashSet<>();
        for (OptionValueEdit edit : edits) {
            if (edit.id() != null && (!existing.contains(edit.id()) || !kept.add(edit.id()))) {
                throw new DomainException(
                        PlatformErrorCode.VALIDATION_FAILED, "A value id is not one of this Option's, or is repeated.");
            }
        }
        Set<UUID> removed = new HashSet<>(existing);
        removed.removeAll(kept);
        if (!removed.isEmpty() && variants.usesAnyValue(removed)) {
            throw new DomainException(CatalogErrorCode.CATALOG_OPTION_VALUE_IN_USE);
        }
        // Two steps with a flush between, so a removed text can come back; shortcut: two values swapping texts in
        // one edit still trip the unique index, rename through a third text first.
        option.removeValues(removed);
        options.saveAndFlush(option);
        option.rename(name);
        option.applyValues(
                edits.stream().map(OptionValueEdit::id).collect(Collectors.<@Nullable UUID>toList()),
                edits.stream().map(OptionValueEdit::value).toList());
        options.saveAndFlush(option);
        log.info("Option {} edited on Product {}", option.getId(), product.getId());
        return OptionView.from(option);
    }

    /** Deletes the Option and its values, unless the Product has a Variant. */
    @Transactional
    public void delete(UserId caller, UUID productId, UUID optionId) {
        Product product = locks.lock(caller, productId);
        ProductOption option =
                options.findByIdAndProductId(optionId, product.getId()).orElseThrow(ProductLocks::notFound);
        if (variants.existsByProductId(product.getId())) {
            throw new DomainException(CatalogErrorCode.CATALOG_OPTIONS_LOCKED);
        }
        options.delete(option);
        options.flush();
        List<ProductOption> rest = options.findWithValues(product.getId());
        for (int i = 0; i < rest.size(); i++) {
            rest.get(i).moveTo(i);
        }
        log.info("Option {} deleted from Product {}", optionId, product.getId());
    }
}
