package com.trinhthanh.marketplace.catalog.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.trinhthanh.marketplace.catalog.exception.CatalogErrorCode;
import com.trinhthanh.marketplace.catalog.internal.entity.enums.ProductStatus;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ProductTest {

    private static Product product(UUID... images) {
        return Product.create(UUID.randomUUID(), "Shirt", "shirt", null, UUID.randomUUID(), List.of(images));
    }

    private static Product active() {
        Product p = product(UUID.randomUUID());
        p.publish(true, true, Instant.EPOCH);
        return p;
    }

    private static void refuses(Runnable action, CatalogErrorCode code) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(
                        DomainException.class, ex -> assertThat(ex.code()).isEqualTo(code));
    }

    @Test
    void publishWhenActiveIsANoOp() {
        assertThat(active().publish(false, false, Instant.EPOCH)).isFalse();
    }

    @Test
    void publishNeedsAVariant() {
        refuses(
                () -> product(UUID.randomUUID()).publish(false, true, Instant.EPOCH),
                CatalogErrorCode.CATALOG_PRODUCT_NOT_PUBLISHABLE);
    }

    @Test
    void publishNeedsAnImage() {
        refuses(() -> product().publish(true, true, Instant.EPOCH), CatalogErrorCode.CATALOG_PRODUCT_NOT_PUBLISHABLE);
    }

    @Test
    void publishNeedsAnActiveShop() {
        refuses(
                () -> product(UUID.randomUUID()).publish(true, false, Instant.EPOCH),
                CatalogErrorCode.CATALOG_PRODUCT_NOT_PUBLISHABLE);
    }

    @Test
    void publishAcceptsAHiddenProductWithEverything() {
        assertThat(product(UUID.randomUUID()).publish(true, true, Instant.EPOCH))
                .isTrue();
    }

    @Test
    void firstPublishSetsTheTimeOnce() {
        Product p = product(UUID.randomUUID());
        Instant first = Instant.parse("2026-01-01T00:00:00Z");
        assertThat(p.publish(true, true, first)).isTrue();
        assertThat(p.getFirstPublishedAt()).isEqualTo(first);
        p.hide();
        assertThat(p.publish(true, true, first.plusSeconds(60))).isTrue();
        assertThat(p.getFirstPublishedAt()).isEqualTo(first);
    }

    @Test
    void hideChangesOnlyAnActiveProduct() {
        Product p = active();
        assertThat(p.hide()).isTrue();
        assertThat(p.getStatus()).isEqualTo(ProductStatus.HIDDEN);
        assertThat(p.hide()).isFalse();
    }

    @Test
    void archiveChangesOnceAndThenNothing() {
        Product p = product();
        assertThat(p.archive()).isTrue();
        assertThat(p.getStatus()).isEqualTo(ProductStatus.ARCHIVED);
        assertThat(p.archive()).isFalse();
    }

    @Test
    void anArchivedProductIsRefused() {
        Product p = product();
        p.archive();
        refuses(p::requireNotArchived, CatalogErrorCode.CATALOG_PRODUCT_ARCHIVED);
        assertThat(product().requireNotArchived()).isNotNull();
    }

    @Test
    void anActiveProductCannotLoseItsLastImage() {
        refuses(() -> active().requireImagesFor(List.of()), CatalogErrorCode.CATALOG_ACTIVE_PRODUCT_NEEDS_IMAGE);
        assertThatCode(() -> active().requireImagesFor(List.of(UUID.randomUUID())))
                .doesNotThrowAnyException();
        assertThatCode(() -> product().requireImagesFor(List.of())).doesNotThrowAnyException();
    }

    @Test
    void aVariantCannotBeDeletedAfterFirstPublication() {
        Product p = product();
        assertThatCode(p::requireVariantDeletable).doesNotThrowAnyException();
        ReflectionTestUtils.setField(p, "firstPublishedAt", Instant.EPOCH);
        refuses(p::requireVariantDeletable, CatalogErrorCode.CATALOG_VARIANT_PUBLISHED);
    }

    @Test
    void optionsAreLockedOnceAVariantExists() {
        assertThatCode(() -> product().requireOptionsEditable(false)).doesNotThrowAnyException();
        refuses(() -> product().requireOptionsEditable(true), CatalogErrorCode.CATALOG_OPTIONS_LOCKED);
    }
}
