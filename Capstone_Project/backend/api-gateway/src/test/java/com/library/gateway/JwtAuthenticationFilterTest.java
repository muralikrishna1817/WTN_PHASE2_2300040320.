package com.library.gateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.library.gateway.filter.JwtAuthenticationFilter;
import com.library.gateway.security.JwtUtil;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class JwtAuthenticationFilterTest {

    private static final String SECRET = "library-management-super-secret-jwt-key-2026-min-32-chars";

    private JwtAuthenticationFilter filter;
    private SecretKey secretKey;

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter(new JwtUtil(SECRET), new ObjectMapper());
        secretKey = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void publicLoginEndpointAllowsUnauthenticatedRequest() {
        MockServerHttpRequest request = MockServerHttpRequest.post("/api/auth/login").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        WebFilterChain chain = ex -> Mono.empty();

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    void protectedEndpointWithoutTokenReturns401() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/books").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        WebFilterChain chain = ex -> Mono.error(new AssertionError("Chain should not be called"));

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        String body = exchange.getResponse().getBodyAsString().block();
        assertThat(body).contains("\"status\":401").contains("\"code\":\"UNAUTHORIZED\"").contains("/api/books");
    }

    @Test
    void internalEndpointIsBlockedWith403EvenWithValidToken() {
        String token = createToken(1L, "admin@library.com", "ADMIN", Instant.now().plusSeconds(3600));
        MockServerHttpRequest request = MockServerHttpRequest.get("/internal/holds")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        WebFilterChain chain = ex -> Mono.error(new AssertionError("Chain should not be called"));

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        String body = exchange.getResponse().getBodyAsString().block();
        assertThat(body).contains("\"status\":403").contains("\"code\":\"FORBIDDEN\"");
    }

    @Test
    void validTokenStripsSpoofedHeadersAndSetsVerifiedClaims() {
        String token = createToken(42L, "member@library.com", "MEMBER", Instant.now().plusSeconds(3600));
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/loans/my")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("X-User-Id", "999")
                .header("X-User-Role", "ADMIN")
                .header("X-Service-Token", "fake-service-token")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        WebFilterChain chain = ex -> {
            forwarded.set(ex);
            return Mono.empty();
        };

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        HttpHeaders headers = forwarded.get().getRequest().getHeaders();
        assertThat(headers.getFirst("X-User-Id")).isEqualTo("42");
        assertThat(headers.getFirst("X-User-Email")).isEqualTo("member@library.com");
        assertThat(headers.getFirst("X-User-Role")).isEqualTo("MEMBER");
        assertThat(headers.containsKey("X-Service-Token")).isFalse();
    }

    @Test
    void expiredTokenReturns401() {
        String expiredToken = createToken(42L, "member@library.com", "MEMBER", Instant.now().minusSeconds(60));
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/books")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        WebFilterChain chain = ex -> Mono.error(new AssertionError("Chain should not be called"));

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        String body = exchange.getResponse().getBodyAsString().block();
        assertThat(body).contains("\"code\":\"INVALID_TOKEN\"");
    }

    private String createToken(Long userId, String email, String role, Instant expiration) {
        return Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(Date.from(expiration))
                .signWith(secretKey)
                .compact();
    }
}
