package com.trinhthanh.marketplace.testsupport;

import java.util.UUID;

/** Categories from the catalog migration, for tests that need one. The ticket tests of later Products use these. */
public final class SeededCategories {

    /** A root: "Điện thoại & Máy tính bảng". */
    public static final UUID ROOT = UUID.fromString("019b0000-0000-7001-8001-000000000001");

    /** A leaf under {@link #ROOT}: "Điện thoại thông minh". */
    public static final UUID LEAF = UUID.fromString("019b0000-0000-7002-8002-000000000002");

    /** Another leaf under {@link #ROOT}: "Máy tính bảng". */
    public static final UUID OTHER_LEAF = UUID.fromString("019b0000-0000-7003-8003-000000000003");

    private SeededCategories() {}
}
