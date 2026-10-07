package com.example.demo.user.repository;

import com.example.demo.user.entity.Role;
import com.example.demo.user.enums.RoleName;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, Long> {
    @EntityGraph(attributePaths = "permissions")
    Optional<Role> findByRoleName(RoleName roleName);

    @EntityGraph(attributePaths = "permissions")
    List<Role> findByUsersId(Long userId);
}
