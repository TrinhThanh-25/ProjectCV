/**
 * The catalog: the platform's Category tree and, in later tickets, Products, Options and Variants. Owns the table
 * {@code categories}. Depends on {@code shared} only for now; each later edge is added with its first use (ADR-0037).
 */
@NullMarked
@ApplicationModule(
        id = "catalog",
        displayName = "Catalog",
        allowedDependencies = {"shared"})
package com.trinhthanh.marketplace.catalog;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
