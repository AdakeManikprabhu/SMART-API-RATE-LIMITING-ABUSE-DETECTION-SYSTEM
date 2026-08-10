package com.ratelimiter.service;

import com.ratelimiter.ratelimit.RateLimitResult;

public interface RateLimitService {
    RateLimitResult checkUserRateLimit(Long userId, String role);
    RateLimitResult checkIpRateLimit(String ipAddress);
    RateLimitResult checkEndpointRateLimit(String identifier, String endpoint, long limit, long windowSeconds);
}
