package com.library.auth.security;

public record AuthPrincipal(Long userId, String email, String role) {
}
