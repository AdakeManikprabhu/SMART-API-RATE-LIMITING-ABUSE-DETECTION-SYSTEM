package com.ratelimiter.service;

import com.ratelimiter.dto.request.LoginRequest;
import com.ratelimiter.dto.request.RegisterRequest;
import com.ratelimiter.dto.response.AuthResponse;
import com.ratelimiter.dto.response.UserResponse;

public interface AuthService {
    UserResponse register(RegisterRequest request);
    AuthResponse login(LoginRequest request);
}
