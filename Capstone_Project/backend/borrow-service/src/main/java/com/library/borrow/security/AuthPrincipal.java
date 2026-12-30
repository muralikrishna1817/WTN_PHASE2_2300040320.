package com.library.borrow.security;

public record AuthPrincipal(Long userId, String email, String role) {
}
