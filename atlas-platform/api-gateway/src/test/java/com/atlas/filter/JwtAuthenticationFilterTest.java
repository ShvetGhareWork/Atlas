package com.atlas.filter;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JwtAuthenticationFilterTest {

    private static final String SECRET = "5367566B59703373367639792F423F4528482B4D6251655468576D5A71347437";
    private final JwtAuthenticationFilter filterFactory = new JwtAuthenticationFilter(SECRET);

    @Test
    void shouldRejectMissingAuthorizationHeader() {
        GatewayFilter filter = filterFactory.apply(new JwtAuthenticationFilter.Config());
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/orders").build());

        filter.filter(exchange, ex -> Mono.empty()).block();
        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }

    @Test
    void shouldRejectInvalidToken() {
        GatewayFilter filter = filterFactory.apply(new JwtAuthenticationFilter.Config());
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token")
                        .build());

        filter.filter(exchange, ex -> Mono.empty()).block();
        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }

    @Test
    void shouldForwardValidTokenAndInjectUsernameHeader() {
        String token = Jwts.builder()
                .setSubject("alice")
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 60000))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
                .compact();

        GatewayFilter filter = filterFactory.apply(new JwtAuthenticationFilter.Config());
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .build());

        AtomicReference<String> forwardedUser = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            forwardedUser.set(ex.getRequest().getHeaders().getFirst("X-Auth-Username"));
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();
        assertEquals("alice", forwardedUser.get());
    }
}
