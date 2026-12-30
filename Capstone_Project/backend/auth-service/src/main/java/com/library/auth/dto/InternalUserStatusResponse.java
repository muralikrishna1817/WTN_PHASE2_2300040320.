package com.library.auth.dto;

import com.library.auth.entity.Role;
import com.library.auth.entity.User;

public record InternalUserStatusResponse(
        Long id,
        String name,
        String email,
        Role role,
        boolean active
) {
    public static InternalUserStatusResponse from(User user) {
        return new InternalUserStatusResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.isActive()
        );
    }
}
