package com.library.auth.controller;

import com.library.auth.dto.InternalUserStatusResponse;
import com.library.auth.service.AuthService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/internal/users")
public class InternalUserController {

    private final AuthService authService;

    public InternalUserController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/{id}/status")
    public ResponseEntity<InternalUserStatusResponse> getUserStatus(@PathVariable Long id) {
        return ResponseEntity.ok(authService.getInternalUserStatus(id));
    }
}
