/** Named interface {@code identity::profile-read}: Reads a User's Profile. Read-only, so any module may depend on it; the writes stay in {@code identity::profile} for {@code user} only (the Profile placement ADR). */
@NullMarked
@NamedInterface("profile-read")
package com.trinhthanh.marketplace.identity.profileread;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.NamedInterface;
