package com.trinhthanh.marketplace.identity.id;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import com.trinhthanh.marketplace.shared.id.TypedId;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UserIdTest {

    @Test
    @DisplayName("Wraps a UUID and compares by value")
    void wrapsUuid() {
        // given
        UUID uuid = UUID.randomUUID();

        // then
        assertThat(new UserId(uuid)).isEqualTo(new UserId(uuid));
        assertThat(new UserId(uuid).value()).isEqualTo(uuid);
    }

    @Test
    @DisplayName("Is a typed ID")
    void isTypedId() {
        // then
        assertThat(new UserId(UUID.randomUUID())).isInstanceOf(TypedId.class);
    }

    @Test
    @DisplayName("Rejects a null UUID")
    @SuppressWarnings("NullAway") // the test passes null on purpose
    void rejectsNull() {
        // when / then
        assertThatNullPointerException().isThrownBy(() -> new UserId(null));
    }
}
