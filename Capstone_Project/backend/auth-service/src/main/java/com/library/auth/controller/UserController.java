package com.library.auth.controller;

import com.library.auth.dto.UpdateProfileRequest;
import com.library.auth.dto.UserResponse;
import com.library.auth.security.AuthPrincipal;
import com.library.auth.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final AuthService authService;

    public UserController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('MEMBER','LIBRARIAN','ADMIN')")
    public ResponseEntity<UserResponse> getMe(@AuthenticationPrincipal AuthPrincipal principal) {
        return ResponseEntity.ok(authService.getProfile(principal.userId()));
    }

    @PutMapping("/me")
    @PreAuthorize("hasAnyRole('MEMBER','LIBRARIAN','ADMIN')")
    public ResponseEntity<UserResponse> updateMe(
            @AuthenticationPrincipal AuthPrincipal principal,
            @Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(authService.updateProfile(principal.userId(), request));
    }
}
