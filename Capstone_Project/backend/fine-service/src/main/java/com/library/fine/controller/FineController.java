package com.library.fine.controller;

import com.library.fine.dto.FineResponse;
import com.library.fine.dto.PagedResponse;
import com.library.fine.dto.UnpaidFineSummaryResponse;
import com.library.fine.entity.FineStatus;
import com.library.fine.security.AuthPrincipal;
import com.library.fine.service.FineService;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/fines")
public class FineController {

    private final FineService fineService;

    public FineController(FineService fineService) {
        this.fineService = fineService;
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('MEMBER')")
    public ResponseEntity<PagedResponse<FineResponse>> getMyFines(
            @AuthenticationPrincipal AuthPrincipal principal,
            @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(fineService.getMyFines(principal.userId(), pageable));
    }

    @GetMapping("/my/unpaid-total")
    @PreAuthorize("hasRole('MEMBER')")
    public ResponseEntity<UnpaidFineSummaryResponse> getMyUnpaidTotal(
            @AuthenticationPrincipal AuthPrincipal principal) {
        return ResponseEntity.ok(fineService.getUnpaidSummary(principal.userId()));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
    public ResponseEntity<PagedResponse<FineResponse>> listFines(
            @RequestParam(required = false) FineStatus status,
            @RequestParam(required = false) Long memberId,
            @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(fineService.listFines(status, memberId, pageable));
    }

    @PostMapping("/{id}/pay")
    @PreAuthorize("hasRole('LIBRARIAN')")
    public ResponseEntity<FineResponse> payFine(@PathVariable Long id) {
        return ResponseEntity.ok(fineService.payFine(id));
    }
}
