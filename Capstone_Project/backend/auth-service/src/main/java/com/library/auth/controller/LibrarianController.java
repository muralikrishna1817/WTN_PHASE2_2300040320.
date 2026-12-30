package com.library.auth.controller;

import com.library.auth.dto.CreateLibrarianRequest;
import com.library.auth.dto.PagedResponse;
import com.library.auth.dto.UpdateStatusRequest;
import com.library.auth.dto.UserResponse;
import com.library.auth.entity.Role;
import com.library.auth.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/librarians")
public class LibrarianController {

    private final AuthService authService;

    public LibrarianController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserResponse> createLibrarian(@Valid @RequestBody CreateLibrarianRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.createLibrarian(request));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PagedResponse<UserResponse>> listLibrarians(
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String q,
            @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return ResponseEntity.ok(authService.listByRole(Role.LIBRARIAN, active, q, pageable));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserResponse> updateLibrarianStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateStatusRequest request) {
        return ResponseEntity.ok(authService.updateUserStatusForRole(id, Role.LIBRARIAN, request.active()));
    }
}
