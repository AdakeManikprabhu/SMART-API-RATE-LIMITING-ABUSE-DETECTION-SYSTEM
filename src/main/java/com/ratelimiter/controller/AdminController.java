package com.ratelimiter.controller;

import com.ratelimiter.dto.request.BlockRequest;
import com.ratelimiter.dto.request.RateLimitConfigDto;
import com.ratelimiter.dto.response.ApiResponse;
import com.ratelimiter.dto.response.UserResponse;
import com.ratelimiter.entity.BlockedEntity;
import com.ratelimiter.entity.RequestLog;
import com.ratelimiter.entity.Violation;
import com.ratelimiter.security.CustomUserDetails;
import com.ratelimiter.service.AdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/users")
    public ResponseEntity<ApiResponse<Page<UserResponse>>> getAllUsers(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success("Users retrieved successfully", adminService.getAllUsers(pageable)));
    }

    @GetMapping("/users/{id}")
    public ResponseEntity<ApiResponse<UserResponse>> getUserById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("User retrieved successfully", adminService.getUserById(id)));
    }

    @GetMapping("/requests")
    public ResponseEntity<ApiResponse<Page<RequestLog>>> getRequestLogs(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success("Request logs retrieved successfully", adminService.getRequestLogs(pageable)));
    }

    @GetMapping("/violations")
    public ResponseEntity<ApiResponse<Page<Violation>>> getViolations(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success("Violations retrieved successfully", adminService.getViolations(pageable)));
    }

    @GetMapping("/blocked")
    public ResponseEntity<ApiResponse<Page<BlockedEntity>>> getBlockedEntities(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success("Blocked entities retrieved successfully", adminService.getBlockedEntities(pageable)));
    }

    @GetMapping("/statistics")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getStatistics() {
        return ResponseEntity.ok(ApiResponse.success("System statistics retrieved successfully", adminService.getSystemStatistics()));
    }

    @PostMapping("/users/{id}/block")
    public ResponseEntity<ApiResponse<String>> blockUser(
            @PathVariable Long id,
            @Valid @RequestBody BlockRequest request,
            @AuthenticationPrincipal CustomUserDetails adminDetails) {
        adminService.blockUser(id, request, adminDetails.getId(), adminDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("User ID " + id + " blocked successfully", null));
    }

    @PostMapping("/users/{id}/unblock")
    public ResponseEntity<ApiResponse<String>> unblockUser(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails adminDetails) {
        adminService.unblockUser(id, adminDetails.getId(), adminDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("User ID " + id + " unblocked successfully", null));
    }

    @PostMapping("/ips/block")
    public ResponseEntity<ApiResponse<String>> blockIp(
            @Valid @RequestBody BlockRequest request,
            @AuthenticationPrincipal CustomUserDetails adminDetails) {
        adminService.blockIp(request, adminDetails.getId(), adminDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("IP " + request.getIpAddress() + " blocked successfully", null));
    }

    @PostMapping("/ips/unblock")
    public ResponseEntity<ApiResponse<String>> unblockIp(
            @RequestParam String ipAddress,
            @AuthenticationPrincipal CustomUserDetails adminDetails) {
        adminService.unblockIp(ipAddress, adminDetails.getId(), adminDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("IP " + ipAddress + " unblocked successfully", null));
    }

    @PostMapping("/rate-limits")
    public ResponseEntity<ApiResponse<String>> updateDynamicRateLimit(
            @Valid @RequestBody RateLimitConfigDto configDto,
            @AuthenticationPrincipal CustomUserDetails adminDetails) {
        adminService.updateDynamicRateLimit(configDto, adminDetails.getId(), adminDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Dynamic rate limit updated successfully for role " + configDto.getRole(), null));
    }
}
