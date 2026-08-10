package com.ratelimiter.service.impl;

import com.ratelimiter.entity.BlockedEntity;
import com.ratelimiter.entity.Severity;
import com.ratelimiter.entity.ViolationType;
import com.ratelimiter.repository.BlockedEntityRepository;
import com.ratelimiter.service.AbuseDetectionService;
import com.ratelimiter.service.RequestLoggingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class AbuseDetectionServiceImpl implements AbuseDetectionService {

    private final StringRedisTemplate redisTemplate;
    private final BlockedEntityRepository blockedEntityRepository;
    private final RequestLoggingService requestLoggingService;

    @Value("${rate-limit.risk.block-threshold:80}")
    private int blockThreshold;

    @Value("${rate-limit.block.duration-minutes:15}")
    private int defaultBlockDurationMinutes;

    private static final List<String> SENSITIVE_ENDPOINTS = List.of(
            "/api/admin", "/api/config", "/api/debug", "/api/internal", "/actuator"
    );

    @Override
    public boolean isBlocked(Long userId, String ipAddress) {
        if (userId != null && Boolean.TRUE.equals(redisTemplate.hasKey("blocked:user:" + userId))) {
            return true;
        }
        return Boolean.TRUE.equals(redisTemplate.hasKey("blocked:ip:" + ipAddress));
    }

    @Override
    public int getRiskScore(Long userId, String ipAddress) {
        String key = (userId != null) ? "risk:user:" + userId : "risk:ip:" + ipAddress;
        String val = redisTemplate.opsForValue().get(key);
        return (val != null) ? Integer.parseInt(val) : 0;
    }

    @Override
    public int addRiskScore(Long userId, String ipAddress, int delta, ViolationType type, String description) {
        String key = (userId != null) ? "risk:user:" + userId : "risk:ip:" + ipAddress;
        Long currentScore = redisTemplate.opsForValue().increment(key, delta);
        redisTemplate.expire(key, 24, TimeUnit.HOURS);

        int newScore = currentScore != null ? currentScore.intValue() : delta;

        Severity severity = (delta >= 25) ? Severity.CRITICAL : (delta >= 15 ? Severity.HIGH : Severity.MEDIUM);
        requestLoggingService.logViolation(userId, ipAddress, type, severity, description, delta);

        log.warn("Risk score updated for User [{}], IP [{}]: +{} (New Total: {})", userId, ipAddress, delta, newScore);

        if (newScore >= blockThreshold) {
            blockEntity(userId, ipAddress, defaultBlockDurationMinutes,
                    "Automatic block triggered: Risk score (" + newScore + ") reached threshold (" + blockThreshold + ")",
                    "SYSTEM_AUTO");
        }

        return newScore;
    }

    @Override
    public void evaluateRequestPattern(Long userId, String ipAddress, String endpoint, int responseStatus, long responseTimeMs) {
        // Pattern 3: Excessive Burst Detection (>20 reqs in 5s)
        String burstKey = "burst:" + ((userId != null) ? "user:" + userId : "ip:" + ipAddress);
        Long burstCount = redisTemplate.opsForValue().increment(burstKey);
        if (burstCount != null && burstCount == 1) {
            redisTemplate.expire(burstKey, 5, TimeUnit.SECONDS);
        }
        if (burstCount != null && burstCount > 20) {
            addRiskScore(userId, ipAddress, 25, ViolationType.EXCESSIVE_BURST,
                    "Excessive request burst detected: " + burstCount + " requests in 5 seconds");
        }

        // Pattern 4: Sensitive Endpoint Scanning
        for (String sensitive : SENSITIVE_ENDPOINTS) {
            if (endpoint.toLowerCase().contains(sensitive)) {
                addRiskScore(userId, ipAddress, 20, ViolationType.ENDPOINT_SCANNING,
                        "Sensitive endpoint scanning attempt: " + endpoint);
                break;
            }
        }

        // Pattern 5: High Error Rate (4xx / 5xx)
        if (responseStatus >= 400 && responseStatus != 429) {
            String errorKey = "errors:" + ((userId != null) ? "user:" + userId : "ip:" + ipAddress);
            Long errorCount = redisTemplate.opsForValue().increment(errorKey);
            if (errorCount != null && errorCount == 1) {
                redisTemplate.expire(errorKey, 60, TimeUnit.SECONDS);
            }
            if (errorCount != null && errorCount > 10) {
                addRiskScore(userId, ipAddress, 15, ViolationType.HIGH_ERROR_RATE,
                        "High HTTP error rate: " + errorCount + " errors within 60 seconds");
            }
        }
    }

    @Override
    @Transactional
    public void blockEntity(Long userId, String ipAddress, int durationMinutes, String reason, String blockedBy) {
        LocalDateTime blockedUntil = LocalDateTime.now().plusMinutes(durationMinutes);

        if (userId != null) {
            redisTemplate.opsForValue().set("blocked:user:" + userId, reason, durationMinutes, TimeUnit.MINUTES);
            BlockedEntity userBlock = BlockedEntity.builder()
                    .userId(userId)
                    .reason(reason)
                    .blockedUntil(blockedUntil)
                    .blockedBy(blockedBy)
                    .active(true)
                    .build();
            blockedEntityRepository.save(userBlock);
            log.warn("Blocked User [{}] for {} mins. Reason: {}", userId, durationMinutes, reason);
        }

        if (ipAddress != null) {
            redisTemplate.opsForValue().set("blocked:ip:" + ipAddress, reason, durationMinutes, TimeUnit.MINUTES);
            BlockedEntity ipBlock = BlockedEntity.builder()
                    .ipAddress(ipAddress)
                    .reason(reason)
                    .blockedUntil(blockedUntil)
                    .blockedBy(blockedBy)
                    .active(true)
                    .build();
            blockedEntityRepository.save(ipBlock);
            log.warn("Blocked IP [{}] for {} mins. Reason: {}", ipAddress, durationMinutes, reason);
        }
    }

    @Override
    @Transactional
    public void unblockEntity(Long userId, String ipAddress) {
        if (userId != null) {
            redisTemplate.delete("blocked:user:" + userId);
            redisTemplate.delete("risk:user:" + userId);
            blockedEntityRepository.findByUserIdAndActiveTrue(userId).ifPresent(block -> {
                block.setActive(false);
                blockedEntityRepository.save(block);
            });
            log.info("Unblocked User [{}]", userId);
        }

        if (ipAddress != null) {
            redisTemplate.delete("blocked:ip:" + ipAddress);
            redisTemplate.delete("risk:ip:" + ipAddress);
            blockedEntityRepository.findByIpAddressAndActiveTrue(ipAddress).ifPresent(block -> {
                block.setActive(false);
                blockedEntityRepository.save(block);
            });
            log.info("Unblocked IP [{}]", ipAddress);
        }
    }
}
