package com.ratelimiter.service.impl;

import com.ratelimiter.ratelimit.RateLimitAlgorithm;
import com.ratelimiter.ratelimit.RateLimitResult;
import com.ratelimiter.service.RateLimitService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class RateLimitServiceImpl implements RateLimitService {

    private final RateLimitAlgorithm rateLimitAlgorithm;
    private final StringRedisTemplate redisTemplate;

    @Value("${rate-limit.user.requests:100}")
    private long defaultUserLimit;

    @Value("${rate-limit.user.window-seconds:60}")
    private long defaultUserWindowSeconds;

    @Value("${rate-limit.premium.requests:500}")
    private long defaultPremiumLimit;

    @Value("${rate-limit.premium.window-seconds:60}")
    private long defaultPremiumWindowSeconds;

    @Value("${rate-limit.admin.requests:10000}")
    private long defaultAdminLimit;

    @Value("${rate-limit.admin.window-seconds:60}")
    private long defaultAdminWindowSeconds;

    @Value("${rate-limit.ip.requests:200}")
    private long defaultIpLimit;

    @Value("${rate-limit.ip.window-seconds:60}")
    private long defaultIpWindowSeconds;

    @Override
    public RateLimitResult checkUserRateLimit(Long userId, String role) {
        String roleName = role.toUpperCase().replace("ROLE_", "");
        long[] limitAndWindow = getDynamicOrFallbackLimit("config:ratelimit:" + roleName,
                "ROLE_PREMIUM_USER".equalsIgnoreCase(role) ? defaultPremiumLimit :
                ("ROLE_ADMIN".equalsIgnoreCase(role) ? defaultAdminLimit : defaultUserLimit),
                "ROLE_PREMIUM_USER".equalsIgnoreCase(role) ? defaultPremiumWindowSeconds :
                ("ROLE_ADMIN".equalsIgnoreCase(role) ? defaultAdminWindowSeconds : defaultUserWindowSeconds));

        String key = "rate:user:" + userId;
        return rateLimitAlgorithm.consume(key, limitAndWindow[0], limitAndWindow[1]);
    }

    @Override
    public RateLimitResult checkIpRateLimit(String ipAddress) {
        long[] limitAndWindow = getDynamicOrFallbackLimit("config:ratelimit:IP", defaultIpLimit, defaultIpWindowSeconds);
        String key = "rate:ip:" + ipAddress;
        return rateLimitAlgorithm.consume(key, limitAndWindow[0], limitAndWindow[1]);
    }

    @Override
    public RateLimitResult checkEndpointRateLimit(String identifier, String endpoint, long limit, long windowSeconds) {
        String key = "rate:endpoint:" + endpoint + ":" + identifier;
        return rateLimitAlgorithm.consume(key, limit, windowSeconds);
    }

    private long[] getDynamicOrFallbackLimit(String redisKey, long fallbackLimit, long fallbackWindow) {
        try {
            String override = redisTemplate.opsForValue().get(redisKey);
            if (override != null && override.contains(":")) {
                String[] parts = override.split(":");
                return new long[]{Long.parseLong(parts[0]), Long.parseLong(parts[1])};
            }
        } catch (Exception ex) {
            log.warn("Failed to parse dynamic limit override for key [{}]: {}", redisKey, ex.getMessage());
        }
        return new long[]{fallbackLimit, fallbackWindow};
    }
}
