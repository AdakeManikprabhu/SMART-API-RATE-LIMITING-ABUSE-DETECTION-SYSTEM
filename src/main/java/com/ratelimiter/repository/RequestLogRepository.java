package com.ratelimiter.repository;

import com.ratelimiter.entity.RequestLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface RequestLogRepository extends JpaRepository<RequestLog, Long> {

    Page<RequestLog> findByUserId(Long userId, Pageable pageable);
    Page<RequestLog> findByIpAddress(String ipAddress, Pageable pageable);
    Page<RequestLog> findByAllowed(Boolean allowed, Pageable pageable);

    long countByCreatedAtAfter(LocalDateTime since);
    long countByAllowedFalseAndCreatedAtAfter(LocalDateTime since);
    long countByRateLimitExceededTrueAndCreatedAtAfter(LocalDateTime since);

    @Query("SELECT r.endpoint, COUNT(r) as reqCount FROM RequestLog r GROUP BY r.endpoint ORDER BY reqCount DESC")
    List<Object[]> findTopEndpoints(Pageable pageable);

    @Query("SELECT r.ipAddress, COUNT(r) as reqCount FROM RequestLog r GROUP BY r.ipAddress ORDER BY reqCount DESC")
    List<Object[]> findTopOffendingIps(Pageable pageable);
}
