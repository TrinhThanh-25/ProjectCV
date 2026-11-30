package com.trinhthanh.marketplace.shared.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.shared.id.SessionId;
import com.trinhthanh.marketplace.shared.id.UserId;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CurrentUserTest {

    private static CurrentUser userWith(Role... roles) {
        UserId id = new UserId(UUID.randomUUID());
        Set<Role> roleSet = Set.of(roles);
        return new CurrentUser() {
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
        CurrentUser user = userWith(Role.BUYER, Role.SELLER);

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
