package com.library.borrow.controller;

import com.library.borrow.dto.*;
import com.library.borrow.entity.LoanStatus;
import com.library.borrow.security.AuthPrincipal;
import com.library.borrow.service.BorrowService;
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
@RequestMapping("/api/loans")
public class LoanController {

    private final BorrowService borrowService;

    public LoanController(BorrowService borrowService) {
        this.borrowService = borrowService;
    }

    @PostMapping
    @PreAuthorize("hasRole('LIBRARIAN')")
    public ResponseEntity<LoanResponse> issueLoan(@Valid @RequestBody IssueLoanRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(borrowService.issueLoan(request));
    }

    @PostMapping("/{id}/return")
    @PreAuthorize("hasRole('LIBRARIAN')")
    public ResponseEntity<LoanResponse> returnLoan(@PathVariable Long id) {
        return ResponseEntity.ok(borrowService.returnLoan(id));
    }

    @PostMapping("/{id}/renew")
    @PreAuthorize("hasAnyRole('MEMBER','LIBRARIAN')")
    public ResponseEntity<LoanResponse> renewLoan(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthPrincipal principal) {
        return ResponseEntity.ok(borrowService.renewLoan(id, principal.userId(), principal.role()));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('MEMBER')")
    public ResponseEntity<PagedResponse<LoanResponse>> getMyLoans(
            @AuthenticationPrincipal AuthPrincipal principal,
            @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(borrowService.getMyLoans(principal.userId(), pageable));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
    public ResponseEntity<PagedResponse<LoanResponse>> listLoans(
            @RequestParam(required = false) LoanStatus status,
            @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) Long bookId,
            @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(borrowService.listLoans(status, memberId, bookId, pageable));
    }

    @PostMapping("/{id}/simulate-overdue")
    @PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
    public ResponseEntity<LoanResponse> simulateOverdue(
            @PathVariable Long id,
            @Valid @RequestBody SimulateOverdueRequest request) {
        return ResponseEntity.ok(borrowService.simulateOverdue(id, request.daysOverdue()));
    }
}
