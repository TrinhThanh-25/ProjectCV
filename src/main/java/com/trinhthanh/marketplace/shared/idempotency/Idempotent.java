package com.trinhthanh.marketplace.shared.idempotency;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a controller method that accepts an optional {@code Idempotency-Key} (concurrency.md#idempotent-requests). With
 * the header, the whole request runs in one transaction with its key row, and a retry gets the first status and body
 * without the work running again. Without it nothing changes. Only for an endpoint whose response holds no secret.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Idempotent {}
