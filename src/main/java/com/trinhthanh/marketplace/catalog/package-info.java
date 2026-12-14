/**
 * The catalog: the platform's Category tree, Sellers' Products and their Images, and in later tickets Options and
 * Variants. Owns the tables {@code categories}, {@code products} and {@code product_images}. Depends on {@code shared},
 * on {@code media::api} (to check Images), on {@code identity::api} and {@code identity::id} (the caller) and on
 * {@code shop::api} and {@code shop::id} (the caller's Shop); each later edge is added with its first use (ADR-0037).
 */
@NullMarked
@ApplicationModule(
        id = "catalog",
        displayName = "Catalog",
        allowedDependencies = {"shared", "media::api", "identity::api", "identity::id", "shop::api", "shop::id"})
package com.trinhthanh.marketplace.catalog;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
