package com.trinhthanh.marketplace.identity.internal.repository;

import com.trinhthanh.marketplace.identity.api.Role;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * The Admin's reads of Users, a custom fragment of {@link UserRepository} (persistence.md#repositories-and-queries):
 * read-only projections built with {@code JdbcClient}, no entities. Implemented by
 * {@link AdminUserListRepositoryImpl}.
 */
public interface AdminUserListRepository {

    /** The filters of the list. {@code text} is already trimmed; {@code status} is an Account status name. */
    record Filter(
            @Nullable String text,
            @Nullable Role role,
            @Nullable String status,
            @Nullable Boolean emailVerified) {}

    /** One row. {@code status} is the stored Account status name. */
    record Row(
            UUID id,
            String email,
            String displayName,
            List<Role> roles,
            String status,
            boolean emailVerified,
            Instant createdAt) {

        public Row {
            roles = List.copyOf(roles);
        }
    }

    /** One User with what only the detail shows. {@code loginLockedUntil} is already null once the lock has run out. */
    record DetailRow(
            Row row,
            @Nullable Instant suspendedAt,
            @Nullable String suspensionReason,
            @Nullable Instant loginLockedUntil,
            @Nullable Instant lastActiveAt,
            @Nullable UUID avatarImageId) {}

    record Result(List<Row> rows, long total) {

        public Result {
            rows = List.copyOf(rows);
        }
    }

    /**
     * One page of Users and the total that match. Two statements, one for the page and one for the count. {@code
     * orderBy} is an ORDER BY list chosen by the caller from a fixed set, never user input.
     */
    Result findAdminUserPage(Filter filter, String orderBy, int limit, long offset);

    /** One User's detail, or empty for an unknown ID. A lock that ended before {@code now} reads as null. */
    Optional<DetailRow> findAdminUserDetail(UUID id, Instant now);
}
