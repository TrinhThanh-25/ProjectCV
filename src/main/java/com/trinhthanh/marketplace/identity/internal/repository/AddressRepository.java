package com.trinhthanh.marketplace.identity.internal.repository;

import com.trinhthanh.marketplace.identity.internal.entity.Address;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Addresses. Every read is scoped to the owning User, so another User's Address is never found. */
public interface AddressRepository extends JpaRepository<Address, UUID> {

    long countByUserId(UUID userId);

    /** The User's Addresses: the Default address first, then the newest created, the higher ID breaking a tie. */
    @Query("""
            select a from Address a
            where a.userId = :userId
            order by a.isDefault desc, a.createdAt desc, a.id desc
            """)
    List<Address> findAllOf(@Param("userId") UUID userId);

    /** One Address of this User. Another User's Address is never found. */
    Optional<Address> findByIdAndUserId(UUID id, UUID userId);

    /** The User's newest Address, the higher ID breaking a tie in creation time: the next default. */
    @Query("""
            select a from Address a
            where a.userId = :userId
            order by a.createdAt desc, a.id desc
            limit 1
            """)
    Optional<Address> findNewestOf(@Param("userId") UUID userId);

    /** The User's Default address, if they have any Address. */
    Optional<Address> findByUserIdAndIsDefaultTrue(UUID userId);
}
