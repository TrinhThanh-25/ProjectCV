package com.trinhthanh.marketplace.user.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * The one approved cross-module cascade (persistence.md#table-ownership-map, user decision 2026-12-07): the foreign key
 * from {@code addresses} to {@code users} is {@code ON DELETE CASCADE}.
 */
@IntegrationTest
class AddressCascadeIT {

    private final JdbcTemplate jdbc;
    private final IdentityDb db;

    AddressCascadeIT(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    @Test
    @DisplayName("Deleting a user row removes the User's Addresses and leaves another User's alone")
    void deletingUserDeletesAddresses() {
        // given
        String doomed = db.insertUser(AuthSupport.newEmail());
        String kept = db.insertUser(AuthSupport.newEmail());
        insertAddress(doomed);
        insertAddress(kept);

        // when
        jdbc.update("delete from users where id = ?::uuid", doomed);

        // then
        assertThat(count(doomed)).isZero();
        assertThat(count(kept)).isEqualTo(1);
    }

    private void insertAddress(String userId) {
        jdbc.update(
                "insert into addresses (id, user_id, recipient_name, phone, line, is_default, created_at, updated_at,"
                        + " version) values (?::uuid, ?::uuid, 'An', '0901234567', '12 Nguyen Hue, District 1', true,"
                        + " now(), now(), 0)",
                UUID.randomUUID().toString(),
                userId);
    }

    private int count(String userId) {
        Integer count =
                jdbc.queryForObject("select count(*) from addresses where user_id = ?::uuid", Integer.class, userId);
        return count == null ? 0 : count;
    }
}
