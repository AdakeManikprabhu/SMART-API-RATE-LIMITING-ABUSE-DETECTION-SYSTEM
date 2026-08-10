package com.ratelimiter.service.impl;

import com.ratelimiter.dto.request.BlockRequest;
import com.ratelimiter.dto.request.RateLimitConfigDto;
import com.ratelimiter.dto.response.UserResponse;
import com.ratelimiter.entity.*;
import com.ratelimiter.exception.ResourceNotFoundException;
import com.ratelimiter.repository.*;
import com.ratelimiter.service.AbuseDetectionService;
import com.ratelimiter.service.AdminService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminServiceImpl implements AdminService {

    private final UserRepository userRepository;
    private final RequestLogRepository requestLogRepository;
    private final ViolationRepository violationRepository;
    private final BlockedEntityRepository blockedEntityRepository;
    private final AuditLogRepository auditLogRepository;
    private final AbuseDetectionService abuseDetectionService;
    private final StringRedisTemplate redisTemplate;

    @Override
    @Transactional(readOnly = true)
    public Page<UserResponse> getAllUsers(Pageable pageable) {
        return userRepository.findAll(pageable).map(user -> UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .role(user.getRole())
                .enabled(user.isEnabled())
                .createdAt(user.getCreatedAt())
                .build());
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + id));
        return UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .role(user.getRole())
                .enabled(user.isEnabled())
                .createdAt(user.getCreatedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RequestLog> getRequestLogs(Pageable pageable) {
        return requestLogRepository.findAll(pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Violation> getViolations(Pageable pageable) {
        return violationRepository.findAll(pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BlockedEntity> getBlockedEntities(Pageable pageable) {
        return blockedEntityRepository.findByActiveTrue(pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getSystemStatistics() {
        LocalDateTime last24Hours = LocalDateTime.now().minusHours(24);

        long totalRequests = requestLogRepository.count();
        long totalRequests24h = requestLogRepository.countByCreatedAtAfter(last24Hours);
        long blockedRequests24h = requestLogRepository.countByAllowedFalseAndCreatedAtAfter(last24Hours);
        long rateLimitViolations24h = requestLogRepository.countByRateLimitExceededTrueAndCreatedAtAfter(last24Hours);
        long activeBlockedEntities = blockedEntityRepository.countByActiveTrue();
        long totalViolations = violationRepository.count();

        Pageable top5 = PageRequest.of(0, 5);
        List<Object[]> topEndpointsRaw = requestLogRepository.findTopEndpoints(top5);
        List<Map<String, Object>> topEndpoints = topEndpointsRaw.stream().map(row -> {
            Map<String, Object> map = new HashMap<>();
            map.put("endpoint", row[0]);
            map.put("count", row[1]);
            return map;
        }).collect(Collectors.toList());

        List<Object[]> topIpsRaw = requestLogRepository.findTopOffendingIps(top5);
        List<Map<String, Object>> topOffendingIps = topIpsRaw.stream().map(row -> {
            Map<String, Object> map = new HashMap<>();
            map.put("ipAddress", row[0]);
            map.put("count", row[1]);
            return map;
        }).collect(Collectors.toList());

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalRequestsAllTime", totalRequests);
        stats.put("totalRequests24h", totalRequests24h);
        stats.put("successfulRequests24h", totalRequests24h - blockedRequests24h);
        stats.put("blockedRequests24h", blockedRequests24h);
        stats.put("rateLimitViolations24h", rateLimitViolations24h);
        stats.put("totalViolationsAllTime", totalViolations);
        stats.put("activeBlockedEntities", activeBlockedEntities);
        stats.put("topEndpoints", topEndpoints);
        stats.put("topOffendingIps", topOffendingIps);

        return stats;
    }

    @Override
    @Transactional
    public void blockUser(Long userId, BlockRequest request, Long adminId, String adminEmail) {
        userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + userId));

        abuseDetectionService.blockEntity(userId, null, request.getDurationMinutes(), request.getReason(), "ADMIN:" + adminEmail);
        recordAuditLog(adminId, adminEmail, "ADMIN_BLOCK_USER", "USER:" + userId, request.getReason());
    }

    @Override
    @Transactional
    public void unblockUser(Long userId, Long adminId, String adminEmail) {
        userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + userId));

        abuseDetectionService.unblockEntity(userId, null);
        recordAuditLog(adminId, adminEmail, "ADMIN_UNBLOCK_USER", "USER:" + userId, "Manual unblock by admin");
    }

    @Override
    @Transactional
    public void blockIp(BlockRequest request, Long adminId, String adminEmail) {
        abuseDetectionService.blockEntity(null, request.getIpAddress(), request.getDurationMinutes(), request.getReason(), "ADMIN:" + adminEmail);
        recordAuditLog(adminId, adminEmail, "ADMIN_BLOCK_IP", "IP:" + request.getIpAddress(), request.getReason());
    }

    @Override
    @Transactional
    public void unblockIp(String ipAddress, Long adminId, String adminEmail) {
        abuseDetectionService.unblockEntity(null, ipAddress);
        recordAuditLog(adminId, adminEmail, "ADMIN_UNBLOCK_IP", "IP:" + ipAddress, "Manual unblock by admin");
    }

    @Override
    public void updateDynamicRateLimit(RateLimitConfigDto configDto, Long adminId, String adminEmail) {
        String key = "config:ratelimit:" + configDto.getRole().toUpperCase();
        redisTemplate.opsForValue().set(key, configDto.getRequests() + ":" + configDto.getWindowSeconds());
        recordAuditLog(adminId, adminEmail, "ADMIN_CHANGE_LIMIT", "ROLE:" + configDto.getRole(),
                "Updated limit to " + configDto.getRequests() + " reqs / " + configDto.getWindowSeconds() + " s");
        log.info("Admin [{}] updated dynamic rate limit for Role [{}]", adminEmail, configDto.getRole());
    }

    private void recordAuditLog(Long adminId, String adminEmail, String action, String target, String reason) {
        AuditLog auditLog = AuditLog.builder()
                .adminId(adminId)
                .adminEmail(adminEmail)
                .action(action)
                .target(target)
                .reason(reason)
                .build();
        auditLogRepository.save(auditLog);
    }
}
