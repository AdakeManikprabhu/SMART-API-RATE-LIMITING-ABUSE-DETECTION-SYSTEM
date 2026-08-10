package com.ratelimiter.ratelimit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FixedWindowRateLimiterTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;

    @InjectMocks
    private FixedWindowRateLimiter rateLimiter;

    @Test
    @DisplayName("Should allow request when counter is within limit")
    void testConsumeAllowed() {
        when(stringRedisTemplate.execute(any(RedisScript.class), anyList(), any()))
                .thenReturn(List.of(5L, 55L));

        RateLimitResult result = rateLimiter.consume("rate:user:1", 100, 60);

        assertTrue(result.isAllowed());
        assertEquals(100, result.getLimit());
        assertEquals(95, result.getRemaining());
        assertEquals(0, result.getRetryAfterSeconds());
    }

    @Test
    @DisplayName("Should reject request and provide retryAfter when limit is exceeded")
    void testConsumeExceeded() {
        when(stringRedisTemplate.execute(any(RedisScript.class), anyList(), any()))
                .thenReturn(List.of(101L, 42L));

        RateLimitResult result = rateLimiter.consume("rate:user:1", 100, 60);

        assertFalse(result.isAllowed());
        assertEquals(100, result.getLimit());
        assertEquals(0, result.getRemaining());
        assertEquals(42, result.getRetryAfterSeconds());
    }
}
