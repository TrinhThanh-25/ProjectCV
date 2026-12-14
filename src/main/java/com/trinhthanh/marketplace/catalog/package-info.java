/**
 * The catalog: the platform's Category tree, Sellers' Products and their Images, and in later tickets Options and
 * Variants. Owns the tables {@code categories}, {@code products}, {@code product_images}, {@code product_options},
 * {@code product_option_values}, {@code variants} and {@code variant_option_values}. Depends on {@code shared},
 * on {@code media::api} (to check Images), on {@code identity::api} and {@code identity::id} (the caller) and on
 * {@code shop::api} and {@code shop::id} (the caller's Shop) and on {@code inventory::api} (Stock) and on {@code platform::exception} (the 400 for an Option value that is not the Option's); each later edge is added with its first use (ADR-0037).
 */
@NullMarked
@ApplicationModule(
        id = "catalog",
        displayName = "Catalog",
        allowedDependencies = {
            "shared",
            "media::api",
            "identity::api",
            "identity::id",
            "shop::api",
            "shop::id",
            "inventory::api",
            "platform::exception"
        })
package com.trinhthanh.marketplace.catalog;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
