package com.ratelimiter.service;

import com.ratelimiter.entity.RequestLog;
import com.ratelimiter.entity.Severity;
import com.ratelimiter.entity.Violation;
import com.ratelimiter.entity.ViolationType;

public interface RequestLoggingService {
    void logRequest(RequestLog requestLog);
    void logViolation(Long userId, String ipAddress, ViolationType type, Severity severity, String description, int riskScoreAdded);
}
