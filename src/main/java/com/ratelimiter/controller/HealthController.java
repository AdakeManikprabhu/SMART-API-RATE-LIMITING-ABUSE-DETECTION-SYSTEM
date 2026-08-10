package com.ratelimiter.controller;

import com.ratelimiter.dto.response.ApiResponse;
import com.ratelimiter.dto.response.HealthResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    @Value("${spring.application.name:smart-api-rate-limiter}")
    private String applicationName;

    @Value("${spring.profiles.active:dev}")
    private String activeProfile;

    @GetMapping
    public ResponseEntity<ApiResponse<HealthResponse>> checkHealth() {
        HealthResponse response = HealthResponse.builder()
                .status("UP")
                .serviceName(applicationName)
                .version("1.0.0")
                .timestamp(LocalDateTime.now())
                .environment(activeProfile)
                .build();

        return ResponseEntity.ok(ApiResponse.success("System operational", response));
    }
}
