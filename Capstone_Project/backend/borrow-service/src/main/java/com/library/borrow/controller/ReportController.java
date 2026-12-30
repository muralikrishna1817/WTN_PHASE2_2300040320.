package com.library.borrow.controller;

import com.library.borrow.dto.LoanReportResponse;
import com.library.borrow.service.BorrowService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final BorrowService borrowService;

    public ReportController(BorrowService borrowService) {
        this.borrowService = borrowService;
    }

    @GetMapping("/loans")
    @PreAuthorize("hasAnyRole('ADMIN','LIBRARIAN')")
    public ResponseEntity<LoanReportResponse> getLoanReport() {
        return ResponseEntity.ok(borrowService.getLoanReport());
    }
}
