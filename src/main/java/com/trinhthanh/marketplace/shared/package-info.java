/**
 * Shared kernel: value types and contracts every module may use. No business logic, no schema. The module is OPEN so
 * every module may use the types in its sub-packages.
 */
@NullMarked
@ApplicationModule(type = ApplicationModule.Type.OPEN)
package com.trinhthanh.marketplace.shared;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
