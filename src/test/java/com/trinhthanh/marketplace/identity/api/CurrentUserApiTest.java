package com.trinhthanh.marketplace.identity.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.identity.id.SessionId;
import com.trinhthanh.marketplace.identity.id.UserId;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CurrentUserApiTest {

    private static CurrentUserApi userWith(Role... roles) {
        UserId id = new UserId(UUID.randomUUID());
        Set<Role> roleSet = Set.of(roles);
        return new CurrentUserApi() {
            @Override
            public UserId id() {
                return id;
            }

            @Override
            public Set<Role> roles() {
                return roleSet;
            }

            @Override
            public SessionId sessionId() {
                return new SessionId(UUID.randomUUID());
            }
        };
    }

    @Test
    @DisplayName("hasRole is true only for a held role")
    void hasRole() {
        // given
        CurrentUserApi user = userWith(Role.BUYER, Role.SELLER);

        // then
        assertThat(user.hasRole(Role.SELLER)).isTrue();
        assertThat(user.hasRole(Role.ADMIN)).isFalse();
    }

    @Test
    @DisplayName("Role names are the API's UPPER_SNAKE strings")
    void roleNames() {
        // then
        assertThat(Role.values()).extracting(Enum::name).containsExactly("BUYER", "SELLER", "ADMIN");
    }
}
