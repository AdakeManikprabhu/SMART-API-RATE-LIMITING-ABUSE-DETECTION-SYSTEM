package com.ratelimiter.service;

import com.ratelimiter.entity.ViolationType;
import com.ratelimiter.repository.BlockedEntityRepository;
import com.ratelimiter.service.impl.AbuseDetectionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AbuseDetectionServiceImplTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Mock
    private BlockedEntityRepository blockedEntityRepository;

    @Mock
    private RequestLoggingService requestLoggingService;

    @InjectMocks
    private AbuseDetectionServiceImpl abuseDetectionService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(abuseDetectionService, "blockThreshold", 80);
        ReflectionTestUtils.setField(abuseDetectionService, "defaultBlockDurationMinutes", 15);
    }

    @Test
    @DisplayName("Should detect blocked user when blocked key exists in Redis")
    void testIsBlockedUserTrue() {
        when(redisTemplate.hasKey("blocked:user:1")).thenReturn(true);

        boolean blocked = abuseDetectionService.isBlocked(1L, "192.168.1.10");

        assertTrue(blocked);
    }

    @Test
    @DisplayName("Should return false when neither user nor IP is blocked")
    void testIsBlockedFalse() {
        when(redisTemplate.hasKey("blocked:user:1")).thenReturn(false);
        when(redisTemplate.hasKey("blocked:ip:192.168.1.10")).thenReturn(false);

        boolean blocked = abuseDetectionService.isBlocked(1L, "192.168.1.10");

        assertFalse(blocked);
    }

    @Test
    @DisplayName("Should increment risk score and log violation")
    void testAddRiskScore() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(eq("risk:user:1"), eq(10L))).thenReturn(10L);

        int newScore = abuseDetectionService.addRiskScore(1L, "192.168.1.10", 10, ViolationType.RATE_LIMIT_EXCEEDED, "Rate limit test");

        assertEquals(10, newScore);
        verify(requestLoggingService, times(1)).logViolation(eq(1L), eq("192.168.1.10"), eq(ViolationType.RATE_LIMIT_EXCEEDED), any(), anyString(), eq(10));
    }
}
