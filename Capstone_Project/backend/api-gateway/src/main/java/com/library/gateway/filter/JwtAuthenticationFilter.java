package com.library.gateway.filter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.library.gateway.security.JwtUtil;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class JwtAuthenticationFilter implements WebFilter, Ordered {

    private static final List<String> PUBLIC_PATHS = List.of(
            "/api/auth/register",
            "/api/auth/login",
            "/actuator/health",
            "/swagger-ui.html",
            "/swagger-ui/",
            "/v3/api-docs",
            "/webjars/"
    );

    private static final List<String> STRIPPED_HEADERS = List.of(
            "X-User-Id",
            "X-User-Email",
            "X-User-Role",
            "X-Service-Token"
    );

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;

    public JwtAuthenticationFilter(JwtUtil jwtUtil, ObjectMapper objectMapper) {
        this.jwtUtil = jwtUtil;
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        if (request.getMethod() == HttpMethod.OPTIONS) {
            return chain.filter(exchange);
        }

        if (isInternalPath(path)) {
            return writeError(exchange, HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "Internal endpoints are not accessible through the gateway", path);
        }

        ServerHttpRequest sanitizedRequest = stripUntrustedHeaders(request);

        if (isPublicPath(path)) {
            return chain.filter(exchange.mutate().request(sanitizedRequest).build());
        }

        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return writeError(exchange, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED",
                    "Missing or invalid Authorization header", path);
        }

        String token = authHeader.substring(7).trim();
        if (token.isEmpty()) {
            return writeError(exchange, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED",
                    "Bearer token is empty", path);
        }

        try {
            Claims claims = jwtUtil.parseAndValidate(token);
            Object userIdObj = claims.get("userId");
            String role = claims.get("role", String.class);
            String email = claims.getSubject();

            if (userIdObj == null || role == null || email == null) {
                return writeError(exchange, HttpStatus.UNAUTHORIZED, "INVALID_TOKEN",
                        "JWT token is missing required claims", path);
            }

            ServerHttpRequest mutatedRequest = sanitizedRequest.mutate()
                    .header("X-User-Id", String.valueOf(userIdObj))
                    .header("X-User-Email", email)
                    .header("X-User-Role", role)
                    .build();

            return chain.filter(exchange.mutate().request(mutatedRequest).build());
        } catch (JwtException | IllegalArgumentException ex) {
            return writeError(exchange, HttpStatus.UNAUTHORIZED, "INVALID_TOKEN",
                    "JWT token is invalid or expired", path);
        }
    }

    private ServerHttpRequest stripUntrustedHeaders(ServerHttpRequest request) {
        return request.mutate()
                .headers(headers -> STRIPPED_HEADERS.forEach(headers::remove))
                .build();
    }

    private boolean isInternalPath(String path) {
        return path.startsWith("/internal/")
                || path.equals("/internal")
                || path.contains("/internal/");
    }

    private boolean isPublicPath(String path) {
        return PUBLIC_PATHS.stream().anyMatch(prefix ->
                prefix.endsWith("/") ? path.startsWith(prefix) : path.equals(prefix) || path.startsWith(prefix + "/"));
    }

    private Mono<Void> writeError(ServerWebExchange exchange, HttpStatus status, String code, String message, String path) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", status.value());
        body.put("code", code);
        body.put("message", message);
        body.put("path", path);

        byte[] bytes;
        try {
            bytes = objectMapper.writeValueAsBytes(body);
        } catch (JsonProcessingException e) {
            String fallback = "{\"status\":" + status.value() + ",\"code\":\"" + code + "\",\"message\":\"" + message + "\"}";
            bytes = fallback.getBytes(StandardCharsets.UTF_8);
        }
        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }
}
