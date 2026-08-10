package com.ratelimiter.repository;

import com.ratelimiter.entity.Violation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

@Repository
public interface ViolationRepository extends JpaRepository<Violation, Long> {

    Page<Violation> findByUserId(Long userId, Pageable pageable);
    Page<Violation> findByIpAddress(String ipAddress, Pageable pageable);
    long countByCreatedAtAfter(LocalDateTime since);
}
