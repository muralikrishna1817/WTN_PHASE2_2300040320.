package com.library.fine.security;

public record AuthPrincipal(Long userId, String email, String role) {
}
