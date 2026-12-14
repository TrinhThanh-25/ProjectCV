package com.trinhthanh.marketplace.catalog.internal.service;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One value of an Option edit: with an {@code id} it renames that value, without one it adds a value. */
public record OptionValueEdit(@Nullable UUID id, String value) {}
