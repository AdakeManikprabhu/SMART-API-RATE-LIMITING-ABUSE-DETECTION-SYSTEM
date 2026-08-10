package com.ratelimiter.service;

import com.ratelimiter.entity.ViolationType;

public interface AbuseDetectionService {

    boolean isBlocked(Long userId, String ipAddress);

    int getRiskScore(Long userId, String ipAddress);

    int addRiskScore(Long userId, String ipAddress, int delta, ViolationType type, String description);

    void evaluateRequestPattern(Long userId, String ipAddress, String endpoint, int responseStatus, long responseTimeMs);

    void blockEntity(Long userId, String ipAddress, int durationMinutes, String reason, String blockedBy);

    void unblockEntity(Long userId, String ipAddress);
}
