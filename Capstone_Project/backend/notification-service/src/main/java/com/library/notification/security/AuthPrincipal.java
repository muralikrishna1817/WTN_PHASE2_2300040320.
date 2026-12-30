package com.library.notification.security;

public record AuthPrincipal(Long userId, String email, String role) {
}
