package com.ratelimiter.controller;

import com.ratelimiter.dto.response.ApiResponse;
import com.ratelimiter.security.CustomUserDetails;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/test")
public class TestController {

    @GetMapping("/public")
    public ResponseEntity<ApiResponse<Map<String, String>>> publicEndpoint() {
        return ResponseEntity.ok(ApiResponse.success(
                "Public endpoint accessed successfully",
                Map.of("access", "PUBLIC", "info", "No authentication required")
        ));
    }

    @GetMapping("/protected")
    public ResponseEntity<ApiResponse<Map<String, Object>>> protectedEndpoint(@AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                "Protected endpoint accessed successfully",
                Map.of(
                        "access", "PROTECTED",
                        "user", userDetails.getUsername(),
                        "role", userDetails.getRoleName()
                )
        ));
    }

    @GetMapping("/heavy")
    public ResponseEntity<ApiResponse<Map<String, String>>> heavyEndpoint() {
        // Simulates heavy processing computation
        return ResponseEntity.ok(ApiResponse.success(
                "Heavy endpoint executed successfully",
                Map.of("operation", "COMPUTE_HEAVY", "status", "FINISHED")
        ));
    }

    @PostMapping("/action")
    public ResponseEntity<ApiResponse<Map<String, String>>> actionEndpoint(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestBody(required = false) Map<String, Object> payload) {
        return ResponseEntity.ok(ApiResponse.success(
                "Action executed successfully",
                Map.of(
                        "executor", userDetails.getUsername(),
                        "actionStatus", "COMPLETED"
                )
        ));
    }
}
