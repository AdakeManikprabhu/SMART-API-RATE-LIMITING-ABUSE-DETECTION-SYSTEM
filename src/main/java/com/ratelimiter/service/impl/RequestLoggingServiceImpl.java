package com.ratelimiter.service.impl;

import com.ratelimiter.entity.RequestLog;
import com.ratelimiter.entity.Severity;
import com.ratelimiter.entity.Violation;
import com.ratelimiter.entity.ViolationType;
import com.ratelimiter.repository.RequestLogRepository;
import com.ratelimiter.repository.ViolationRepository;
import com.ratelimiter.service.RequestLoggingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class RequestLoggingServiceImpl implements RequestLoggingService {

    private final RequestLogRepository requestLogRepository;
    private final ViolationRepository violationRepository;

    @Async
    @Override
    @Transactional
    public void logRequest(RequestLog requestLog) {
        try {
            requestLogRepository.save(requestLog);
            log.debug("Async saved RequestLog ID [{}] for endpoint [{}]", requestLog.getRequestId(), requestLog.getEndpoint());
        } catch (Exception ex) {
            log.error("Failed to async save RequestLog: {}", ex.getMessage());
        }
    }

    @Async
    @Override
    @Transactional
    public void logViolation(Long userId, String ipAddress, ViolationType type, Severity severity, String description, int riskScoreAdded) {
        try {
            Violation violation = Violation.builder()
                    .userId(userId)
                    .ipAddress(ipAddress)
                    .violationType(type)
                    .severity(severity)
                    .description(description)
                    .riskScoreAdded(riskScoreAdded)
                    .build();
            violationRepository.save(violation);
            log.info("Violation recorded: User [{}], IP [{}], Type [{}], Risk +{}", userId, ipAddress, type, riskScoreAdded);
        } catch (Exception ex) {
            log.error("Failed to async save Violation: {}", ex.getMessage());
        }
    }
}
