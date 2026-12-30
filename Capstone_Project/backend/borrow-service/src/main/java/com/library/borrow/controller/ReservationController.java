package com.library.borrow.controller;

import com.library.borrow.dto.PagedResponse;
import com.library.borrow.dto.ReservationRequest;
import com.library.borrow.dto.ReservationResponse;
import com.library.borrow.entity.ReservationStatus;
import com.library.borrow.security.AuthPrincipal;
import com.library.borrow.service.ReservationService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @PostMapping
    @PreAuthorize("hasRole('MEMBER')")
    public ResponseEntity<ReservationResponse> createReservation(
            @AuthenticationPrincipal AuthPrincipal principal,
            @Valid @RequestBody ReservationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reservationService.createReservation(principal.userId(), principal.email(), request.bookId()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('MEMBER')")
    public ResponseEntity<Void> cancelReservation(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthPrincipal principal) {
        reservationService.cancelReservation(id, principal.userId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('MEMBER')")
    public ResponseEntity<PagedResponse<ReservationResponse>> getMyReservations(
            @AuthenticationPrincipal AuthPrincipal principal,
            @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(reservationService.getMyReservations(principal.userId(), pageable));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
    public ResponseEntity<PagedResponse<ReservationResponse>> listReservations(
            @RequestParam(required = false) ReservationStatus status,
            @RequestParam(required = false) Long bookId,
            @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(reservationService.listReservations(status, bookId, pageable));
    }
}
