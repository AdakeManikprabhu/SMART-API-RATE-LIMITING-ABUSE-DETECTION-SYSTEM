package com.ratelimiter.ratelimit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class FixedWindowRateLimiter implements RateLimitAlgorithm {

    private final StringRedisTemplate stringRedisTemplate;

    private static final String LUA_SCRIPT =
            "local current = redis.call('INCR', KEYS[1]) " +
            "if tonumber(current) == 1 then " +
            "    redis.call('EXPIRE', KEYS[1], ARGV[1]) " +
            "end " +
            "local ttl = redis.call('TTL', KEYS[1]) " +
            "return {current, ttl}";

    private final RedisScript<List> redisScript = new DefaultRedisScript<>(LUA_SCRIPT, List.class);

    @Override
    public RateLimitResult consume(String key, long limit, long windowSeconds) {
        try {
            List<Long> result = stringRedisTemplate.execute(
                    redisScript,
                    Collections.singletonList(key),
                    String.valueOf(windowSeconds)
            );

            if (result != null && result.size() == 2) {
                long currentCount = result.get(0);
                long ttlSeconds = result.get(1);

                // Handle case where TTL might be -1 or -2
                if (ttlSeconds < 0) {
                    ttlSeconds = windowSeconds;
                }

                boolean allowed = currentCount <= limit;
                long remaining = Math.max(0, limit - currentCount);
                long retryAfter = allowed ? 0 : ttlSeconds;

                return RateLimitResult.builder()
                        .allowed(allowed)
                        .limit(limit)
                        .remaining(remaining)
                        .resetTimeSeconds(ttlSeconds)
                        .retryAfterSeconds(retryAfter)
                        .build();
            }
        } catch (Exception ex) {
            log.error("Redis error in FixedWindowRateLimiter for key [{}]: {}. Fallback: Allow request.", key, ex.getMessage());
        }

        // Fallback: If Redis is unavailable, allow request gracefully
        return RateLimitResult.builder()
                .allowed(true)
                .limit(limit)
                .remaining(limit)
                .resetTimeSeconds(windowSeconds)
                .retryAfterSeconds(0)
                .build();
    }
}
