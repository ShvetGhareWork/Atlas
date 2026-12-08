package com.atlas.service;

import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    private static final String TEST_SECRET = "5367566B59703373367639792F423F4528482B4D6251655468576D5A71347437";
    private final JwtService jwtService = new JwtService(TEST_SECRET, 3600000L);

    @Test
    void shouldGenerateAndValidateToken() {
        String token = jwtService.generateToken("alice");
        assertNotNull(token);
        assertEquals("alice", jwtService.extractUsername(token));
        assertTrue(jwtService.getRemainingExpirationMillis(token) > 0);
    }

    @Test
    void shouldRejectTamperedToken() {
        String token = jwtService.generateToken("alice") + "tampered";
        assertThrows(JwtException.class, () -> jwtService.validateToken(token));
    }
}
