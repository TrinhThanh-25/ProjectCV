package com.example.demo.user.repository;

import com.example.demo.user.entity.Address;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AddressRepository extends JpaRepository<Address, Long> {
    boolean existsByUserId(Long userId);

    Optional<Address> findFirstByUserIdAndIdNotOrderByIdDesc(Long userId, Long addressId);

    List<Address> findByUserId(Long userId);

    List<Address> findByUserIdAndIsDefaultTrue(Long userId);

    Optional<Address> findByUserIdAndId(Long userId, Long addressId);
}
