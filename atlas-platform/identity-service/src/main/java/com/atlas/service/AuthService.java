package com.atlas.service;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.atlas.common.exception.DuplicateResourceException;
import com.atlas.common.exception.UnauthorizedException;
import com.atlas.dto.AuthRequest;
import com.atlas.dto.AuthResponse;
import com.atlas.dto.RegisterRequest;
import com.atlas.model.User;
import com.atlas.repo.UserRepository;

import io.jsonwebtoken.JwtException;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class AuthService {

    private static final String REVOKED_PREFIX = "revoked_token:";

    private final UserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final StringRedisTemplate redisTemplate;

    @Autowired
    public AuthService(
            UserRepository repository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuthenticationManager authenticationManager,
            @Autowired(required = false) StringRedisTemplate redisTemplate) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
        this.redisTemplate = redisTemplate;
    }

    public String registerUser(RegisterRequest request) {
        if (repository.existsByUsername(request.getUsername())) {
            throw new DuplicateResourceException("Username already exists: " + request.getUsername());
        }
        if (repository.existsByEmail(request.getEmail())) {
            throw new DuplicateResourceException("Email already registered: " + request.getEmail());
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole("ROLE_USER");
        repository.save(user);
        return "User registered successfully";
    }

    public AuthResponse login(AuthRequest request) {
        try {
            Authentication authenticate = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));
            if (!authenticate.isAuthenticated()) {
                throw new UnauthorizedException("Invalid credentials");
            }
            String token = jwtService.generateToken(request.getUsername());
            return new AuthResponse(token, "Bearer", request.getUsername(), jwtService.getExpirationMillis());
        } catch (AuthenticationException ex) {
            throw new UnauthorizedException("Invalid username or password");
        }
    }

    public String validateToken(String token) {
        try {
            if (isTokenRevoked(token)) {
                throw new UnauthorizedException("Token has been revoked");
            }
            return jwtService.extractUsername(token);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new UnauthorizedException("Invalid or expired JWT token");
        }
    }

    public void logout(String token) {
        try {
            long remainingMs = jwtService.getRemainingExpirationMillis(token);
            if (redisTemplate != null && remainingMs > 0) {
                redisTemplate.opsForValue().set(REVOKED_PREFIX + token, "revoked", Duration.ofMillis(remainingMs));
            }
        } catch (Exception ex) {
            log.warn("Could not record token revocation in Redis: {}", ex.getMessage());
        }
    }

    private boolean isTokenRevoked(String token) {
        if (redisTemplate == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(REVOKED_PREFIX + token));
        } catch (Exception ex) {
            log.warn("Redis unavailable during token revocation check: {}", ex.getMessage());
            return false;
        }
    }
}
