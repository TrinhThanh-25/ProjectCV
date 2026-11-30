package com.trinhthanh.marketplace.user.internal.repository;

import com.trinhthanh.marketplace.user.internal.entity.Session;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Sessions. A revoked Session keeps its row until the cleanup job, because reuse detection still needs its tokens. */
public interface SessionRepository extends JpaRepository<Session, UUID> {}
