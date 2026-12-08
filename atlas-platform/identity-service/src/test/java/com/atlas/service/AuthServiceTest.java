package com.atlas.service;

import com.atlas.common.exception.DuplicateResourceException;
import com.atlas.common.exception.UnauthorizedException;
import com.atlas.dto.AuthRequest;
import com.atlas.dto.AuthResponse;
import com.atlas.dto.RegisterRequest;
import com.atlas.model.User;
import com.atlas.repo.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository repository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuthenticationManager authenticationManager;

    private JwtService jwtService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService("5367566B59703373367639792F423F4528482B4D6251655468576D5A71347437", 3600000L);
        authService = new AuthService(repository, passwordEncoder, jwtService, authenticationManager, null);
    }

    @Test
    void shouldRegisterUserSuccessfully() {
        RegisterRequest req = new RegisterRequest("alice", "alice@example.com", "secret123");
        when(repository.existsByUsername("alice")).thenReturn(false);
        when(repository.existsByEmail("alice@example.com")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("encoded");

        String result = authService.registerUser(req);
        assertEquals("User registered successfully", result);
        verify(repository).save(any(User.class));
    }

    @Test
    void shouldThrowConflictOnDuplicateUsername() {
        RegisterRequest req = new RegisterRequest("alice", "alice@example.com", "secret123");
        when(repository.existsByUsername("alice")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> authService.registerUser(req));
    }

    @Test
    void shouldLoginAndReturnJwtResponse() {
        Authentication auth = mock(Authentication.class);
        when(auth.isAuthenticated()).thenReturn(true);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(auth);

        AuthResponse response = authService.login(new AuthRequest("alice", "secret123"));
        assertEquals("Bearer", response.getTokenType());
        assertEquals("alice", response.getUsername());
        assertNotNull(response.getToken());
        assertEquals("alice", authService.validateToken(response.getToken()));
    }

    @Test
    void shouldThrowUnauthorizedOnBadCredentials() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));
        assertThrows(UnauthorizedException.class, () -> authService.login(new AuthRequest("alice", "wrong")));
    }
}
