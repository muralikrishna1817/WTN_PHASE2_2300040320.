package com.library.fine.controller;

import com.library.fine.dto.FineReportResponse;
import com.library.fine.service.FineService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
public class FineReportController {

    private final FineService fineService;

    public FineReportController(FineService fineService) {
        this.fineService = fineService;
    }

    @GetMapping("/fines")
    @PreAuthorize("hasAnyRole('ADMIN','LIBRARIAN')")
    public ResponseEntity<FineReportResponse> getFineReport() {
        return ResponseEntity.ok(fineService.getFineReport());
    }
}
