package com.atlas.common.exception;

import com.atlas.common.dto.ErrorResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void shouldMapResourceNotFoundTo404() {
        ResponseEntity<ErrorResponse> response = handler.handleNotFound(new ResourceNotFoundException("Missing item"));
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Missing item", response.getBody().getMessage());
    }

    @Test
    void shouldMapConflictExceptionsTo409() {
        ResponseEntity<ErrorResponse> stockResp = handler.handleConflict(new InsufficientStockException("Out of stock"));
        assertEquals(HttpStatus.CONFLICT, stockResp.getStatusCode());

        ResponseEntity<ErrorResponse> dupResp = handler.handleConflict(new DuplicateResourceException("Duplicate user"));
        assertEquals(HttpStatus.CONFLICT, dupResp.getStatusCode());
    }

    @Test
    void shouldMapUnauthorizedTo401() {
        ResponseEntity<ErrorResponse> response = handler.handleUnauthorized(new UnauthorizedException("Bad token"));
        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(401, response.getBody().getStatus());
    }
}
