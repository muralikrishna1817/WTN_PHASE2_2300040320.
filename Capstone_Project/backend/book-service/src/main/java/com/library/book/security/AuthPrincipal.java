package com.library.book.security;

public record AuthPrincipal(Long userId, String email, String role) {
}
