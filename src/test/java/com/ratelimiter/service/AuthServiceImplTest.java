package com.ratelimiter.service;

import com.ratelimiter.dto.request.LoginRequest;
import com.ratelimiter.dto.request.RegisterRequest;
import com.ratelimiter.dto.response.AuthResponse;
import com.ratelimiter.dto.response.UserResponse;
import com.ratelimiter.entity.Role;
import com.ratelimiter.entity.User;
import com.ratelimiter.exception.DuplicateResourceException;
import com.ratelimiter.exception.InvalidCredentialsException;
import com.ratelimiter.repository.UserRepository;
import com.ratelimiter.security.JwtService;
import com.ratelimiter.service.impl.AuthServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthServiceImpl authService;

    private User sampleUser;
    private RegisterRequest registerRequest;
    private LoginRequest loginRequest;

    @BeforeEach
    void setUp() {
        sampleUser = User.builder()
                .id(1L)
                .username("manik")
                .email("manik@example.com")
                .password("encoded_password")
                .role(Role.ROLE_USER)
                .enabled(true)
                .build();

        registerRequest = RegisterRequest.builder()
                .username("manik")
                .email("manik@example.com")
                .password("password123")
                .build();

        loginRequest = LoginRequest.builder()
                .email("manik@example.com")
                .password("password123")
                .build();
    }

    @Test
    @DisplayName("Should successfully register a new user")
    void testRegisterSuccess() {
        when(userRepository.existsByEmail(anyString())).thenReturn(false);
        when(userRepository.existsByUsername(anyString())).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("encoded_password");
        when(userRepository.save(any(User.class))).thenReturn(sampleUser);

        UserResponse response = authService.register(registerRequest);

        assertNotNull(response);
        assertEquals("manik", response.getUsername());
        assertEquals("manik@example.com", response.getEmail());
        assertEquals(Role.ROLE_USER, response.getRole());
        verify(userRepository, times(1)).save(any(User.class));
    }

    @Test
    @DisplayName("Should throw DuplicateResourceException when registering existing email")
    void testRegisterDuplicateEmail() {
        when(userRepository.existsByEmail(registerRequest.getEmail())).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> authService.register(registerRequest));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should successfully authenticate valid user login and return JWT token")
    void testLoginSuccess() {
        when(userRepository.findByEmail(loginRequest.getEmail())).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("password123", "encoded_password")).thenReturn(true);
        when(jwtService.generateToken(any(), any(UserDetails.class))).thenReturn("mocked_jwt_token");
        when(jwtService.getExpirationTime()).thenReturn(86400000L);

        AuthResponse response = authService.login(loginRequest);

        assertNotNull(response);
        assertEquals("mocked_jwt_token", response.getToken());
        assertEquals("manik@example.com", response.getEmail());
        assertEquals("ROLE_USER", response.getRole());
    }

    @Test
    @DisplayName("Should throw InvalidCredentialsException when login password is wrong")
    void testLoginInvalidPassword() {
        when(userRepository.findByEmail(loginRequest.getEmail())).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("wrong_password", "encoded_password")).thenReturn(false);

        loginRequest.setPassword("wrong_password");

        assertThrows(InvalidCredentialsException.class, () -> authService.login(loginRequest));
    }
}
