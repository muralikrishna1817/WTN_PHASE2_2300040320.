package com.library.fine.controller;

import com.library.fine.dto.CreateFineRequest;
import com.library.fine.dto.FineResponse;
import com.library.fine.dto.UnpaidFineSummaryResponse;
import com.library.fine.service.FineService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/internal/fines")
public class InternalFineController {

    private final FineService fineService;

    public InternalFineController(FineService fineService) {
        this.fineService = fineService;
    }

    @GetMapping("/member/{memberId}/unpaid-total")
    public ResponseEntity<UnpaidFineSummaryResponse> getUnpaidTotal(@PathVariable Long memberId) {
        return ResponseEntity.ok(fineService.getUnpaidSummary(memberId));
    }

    @PostMapping
    public ResponseEntity<FineResponse> createFine(@Valid @RequestBody CreateFineRequest request) {
        return ResponseEntity.ok(fineService.createFineIdempotent(request));
    }
}
