package com.ratelimiter.service;

import com.ratelimiter.dto.request.BlockRequest;
import com.ratelimiter.dto.request.RateLimitConfigDto;
import com.ratelimiter.dto.response.UserResponse;
import com.ratelimiter.entity.BlockedEntity;
import com.ratelimiter.entity.RequestLog;
import com.ratelimiter.entity.Violation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Map;

public interface AdminService {

    Page<UserResponse> getAllUsers(Pageable pageable);

    UserResponse getUserById(Long id);

    Page<RequestLog> getRequestLogs(Pageable pageable);

    Page<Violation> getViolations(Pageable pageable);

    Page<BlockedEntity> getBlockedEntities(Pageable pageable);

    Map<String, Object> getSystemStatistics();

    void blockUser(Long userId, BlockRequest request, Long adminId, String adminEmail);

    void unblockUser(Long userId, Long adminId, String adminEmail);

    void blockIp(BlockRequest request, Long adminId, String adminEmail);

    void unblockIp(String ipAddress, Long adminId, String adminEmail);

    void updateDynamicRateLimit(RateLimitConfigDto configDto, Long adminId, String adminEmail);
}
