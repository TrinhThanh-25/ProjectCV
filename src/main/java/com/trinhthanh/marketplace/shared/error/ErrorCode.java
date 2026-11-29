package com.trinhthanh.marketplace.shared.error;

/**
 * A stable, machine-readable error code and the catalog entry behind it (ADR-0019). Each module declares its codes in
 * an enum that implements this interface. The status is a plain {@code int} so {@code shared} stays free of Spring Web
 * types such as {@code HttpStatus}.
 */
public interface ErrorCode {

    /** The wire value of the Problem Details {@code code}. Never renamed or reused for another meaning. */
    String name();

    int httpStatus();

    /** One line of English. The default {@code detail} of the response. */
    String description();
}
