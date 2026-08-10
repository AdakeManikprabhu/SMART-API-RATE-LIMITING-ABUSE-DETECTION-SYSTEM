package com.ratelimiter.repository;

import com.ratelimiter.entity.BlockedEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface BlockedEntityRepository extends JpaRepository<BlockedEntity, Long> {

    Optional<BlockedEntity> findByUserIdAndActiveTrue(Long userId);
    Optional<BlockedEntity> findByIpAddressAndActiveTrue(String ipAddress);
    Page<BlockedEntity> findByActiveTrue(Pageable pageable);
    long countByActiveTrue();
}
