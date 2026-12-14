package com.trinhthanh.marketplace.catalog.internal.service;

import com.trinhthanh.marketplace.catalog.exception.CatalogErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * Creating and replacing a Seller's Variants. Not transactional itself: each call is one transaction in
 * {@link VariantWriter}, so a unique violation can be answered after it rolled back. The constraint name decides the
 * answer (concurrency.md: the database decides, never an earlier read).
 */
@Service
public class VariantService {

    private final VariantWriter writer;

    VariantService(VariantWriter writer) {
        this.writer = writer;
    }

    /** Creates a Variant and its Stock. */
    public VariantView create(UserId caller, UUID productId, VariantDetails details) {
        try {
            return writer.create(caller, productId, details);
        } catch (DataIntegrityViolationException ex) {
            throw answer(ex).orElseThrow(() -> ex);
        }
    }

    /** Replaces a Variant's SKU, price and Image, and sets its On-hand quantity, all or nothing. */
    public VariantView replace(UserId caller, UUID productId, UUID variantId, VariantDetails details) {
        try {
            return writer.replace(caller, productId, variantId, details);
        } catch (DataIntegrityViolationException ex) {
            throw answer(ex).orElseThrow(() -> ex);
        }
    }

    /** Deletes a Variant and its Stock, while its Product has never been published. */
    public void delete(UserId caller, UUID productId, UUID variantId) {
        writer.delete(caller, productId, variantId);
    }

    private static Optional<DomainException> answer(DataIntegrityViolationException ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException c) {
                if ("uk_variants_shop_id_lower_sku".equals(c.getConstraintName())) {
                    return Optional.of(new DomainException(CatalogErrorCode.CATALOG_SKU_TAKEN));
                }
                if ("uk_variants_product_id_combination_key".equals(c.getConstraintName())) {
                    return Optional.of(new DomainException(CatalogErrorCode.CATALOG_COMBINATION_TAKEN));
                }
                return Optional.empty();
            }
        }
        return Optional.empty();
    }
}
