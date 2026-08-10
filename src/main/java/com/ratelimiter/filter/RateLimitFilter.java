package com.ratelimiter.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.ratelimiter.entity.RequestLog;
import com.ratelimiter.entity.ViolationType;
import com.ratelimiter.ratelimit.RateLimitResult;
import com.ratelimiter.security.CustomUserDetails;
import com.ratelimiter.service.AbuseDetectionService;
import com.ratelimiter.service.RateLimitService;
import com.ratelimiter.service.RequestLoggingService;
import com.ratelimiter.util.IPUtils;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimitService rateLimitService;
    private final AbuseDetectionService abuseDetectionService;
    private final RequestLoggingService requestLoggingService;
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/v3/api-docs") || path.startsWith("/swagger-ui");
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {

        long startTime = System.currentTimeMillis();
        String requestId = "REQ-" + UUID.randomUUID().toString().substring(0, 8);
        String clientIp = IPUtils.getClientIpAddress(request);
        String endpoint = request.getRequestURI();
        String method = request.getMethod();
        String userAgent = request.getHeader("User-Agent");

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Long userId = null;
        String role = null;

        if (authentication != null && authentication.getPrincipal() instanceof CustomUserDetails userDetails) {
            userId = userDetails.getId();
            role = userDetails.getRoleName();
        }

        // 1. Check Block Status
        if (abuseDetectionService.isBlocked(userId, clientIp)) {
            log.warn("Blocked request intercepted for IP [{}] User [{}] on path [{}]", clientIp, userId, endpoint);
            response.setStatus(HttpStatus.FORBIDDEN.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);

            Map<String, Object> errorBody = new HashMap<>();
            errorBody.put("status", HttpStatus.FORBIDDEN.value());
            errorBody.put("message", "Access denied: Account or IP address is temporarily blocked due to suspicious activity.");
            errorBody.put("requestId", requestId);
            errorBody.put("path", endpoint);

            objectMapper.writeValue(response.getOutputStream(), errorBody);

            logRequest(requestId, userId, clientIp, endpoint, method, HttpStatus.FORBIDDEN.value(),
                    System.currentTimeMillis() - startTime, userAgent, false, false, abuseDetectionService.getRiskScore(userId, clientIp));
            return;
        }

        // 2. Check Rate Limits
        RateLimitResult ipResult = rateLimitService.checkIpRateLimit(clientIp);
        RateLimitResult userResult = (userId != null) ? rateLimitService.checkUserRateLimit(userId, role) : null;
        RateLimitResult effectiveResult = (userResult != null) ? userResult : ipResult;

        response.setHeader("X-RateLimit-Limit", String.valueOf(effectiveResult.getLimit()));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(effectiveResult.getRemaining()));
        response.setHeader("X-RateLimit-Reset", String.valueOf(effectiveResult.getResetTimeSeconds()));
        response.setHeader("X-Request-ID", requestId);

        boolean rateLimitExceeded = !ipResult.isAllowed() || (userResult != null && !userResult.isAllowed());

        if (rateLimitExceeded) {
            long retryAfter = Math.max(ipResult.getRetryAfterSeconds(), userResult != null ? userResult.getRetryAfterSeconds() : 0);

            // Rate limit violation increases risk score
            abuseDetectionService.addRiskScore(userId, clientIp, 10, ViolationType.RATE_LIMIT_EXCEEDED,
                    "Rate limit exceeded on endpoint: " + endpoint);

            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setHeader("Retry-After", String.valueOf(retryAfter));

            Map<String, Object> errorBody = new HashMap<>();
            errorBody.put("status", HttpStatus.TOO_MANY_REQUESTS.value());
            errorBody.put("message", "Rate limit exceeded. Please try again later.");
            errorBody.put("retryAfter", retryAfter);
            errorBody.put("requestId", requestId);
            errorBody.put("path", endpoint);

            objectMapper.writeValue(response.getOutputStream(), errorBody);

            logRequest(requestId, userId, clientIp, endpoint, method, HttpStatus.TOO_MANY_REQUESTS.value(),
                    System.currentTimeMillis() - startTime, userAgent, false, true, abuseDetectionService.getRiskScore(userId, clientIp));
            return;
        }

        // 3. Process API Request
        try {
            filterChain.doFilter(request, response);
        } finally {
            long responseTimeMs = System.currentTimeMillis() - startTime;
            int responseStatus = response.getStatus();

            // 4. Behavioral Analysis & Pattern Evaluation
            abuseDetectionService.evaluateRequestPattern(userId, clientIp, endpoint, responseStatus, responseTimeMs);

            // 5. Async Audit Log
            logRequest(requestId, userId, clientIp, endpoint, method, responseStatus,
                    responseTimeMs, userAgent, true, false, abuseDetectionService.getRiskScore(userId, clientIp));
        }
    }

    private void logRequest(String requestId, Long userId, String ip, String endpoint, String method,
                            int status, long timeMs, String userAgent, boolean allowed, boolean rateExceeded, int riskScore) {
        RequestLog logEntry = RequestLog.builder()
                .requestId(requestId)
                .userId(userId)
                .ipAddress(ip)
                .endpoint(endpoint)
                .httpMethod(method)
                .responseStatus(status)
                .responseTime(timeMs)
                .userAgent(userAgent)
                .allowed(allowed)
                .rateLimitExceeded(rateExceeded)
                .riskScore(riskScore)
                .build();
        requestLoggingService.logRequest(logEntry);
    }
}
