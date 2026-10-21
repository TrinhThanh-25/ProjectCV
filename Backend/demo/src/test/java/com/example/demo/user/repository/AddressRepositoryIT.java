package com.example.demo.user.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.user.entity.Address;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AddressRepositoryIT extends RepositoryIntegrationSupport {

    private UserFixtures users;

    @Autowired
    AddressRepository repository;

    @BeforeEach
    void setUpFixtures() {
        users = new UserFixtures(entityManager, transactionManager);
    }

    @Test
    void findByUserId_shouldReturnOnlyUsersAddresses() {
        Long owner = users.user();
        Long other = users.user();
        Long primary = users.address(owner, true);
        users.address(owner, false);
        users.address(other, true);

        assertThat(repository.findByUserId(owner).size()).isEqualTo(2);
    }

    @Test
    void findByUserIdAndIsDefaultTrue_shouldReturnOnlyDefaultAddress() {
        Long owner = users.user();
        Long other = users.user();
        Long primary = users.address(owner, true);
        users.address(owner, false);
        users.address(other, true);

        assertThat(
            repository.findByUserIdAndIsDefaultTrue(owner).stream().map(Address::getId).toList()
        ).isEqualTo(List.of(primary));
    }

    @Test
    void findByUserIdAndId_shouldExcludeForeignAddress() {
        Long owner = users.user();
        Long other = users.user();
        Long primary = users.address(owner, true);
        users.address(owner, false);
        users.address(other, true);

        assertThat(repository.findByUserIdAndId(other, primary).isEmpty()).isTrue();
    }

    @Test
    void findByUserIdAndId_shouldReturnOwnedAddress() {
        Long owner = users.user();
        Long other = users.user();
        Long primary = users.address(owner, true);
        users.address(owner, false);
        users.address(other, true);

        assertThat(
            repository.findByUserIdAndId(owner, primary).orElseThrow().getUser().getId()
        ).isEqualTo(owner);
    }

    @Test
    void remove_shouldCascadeToOwnedAddresses_whenUserIsDeleted() {
        Long user = users.user();
        Long address = users.address(user, false);
        jdbc.update("DELETE FROM users WHERE id=?", user);

        assertThat(
            jdbc.queryForObject("SELECT COUNT(*) FROM addresses WHERE id=?", Long.class, address)
        ).isEqualTo(0L);
    }
}
