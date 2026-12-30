package com.library.book.controller;

import com.library.book.dto.InternalBookResponse;
import com.library.book.dto.StockHoldRequest;
import com.library.book.dto.StockHoldResponse;
import com.library.book.service.StockHoldService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/internal")
public class InternalStockController {

    private final StockHoldService stockHoldService;

    public InternalStockController(StockHoldService stockHoldService) {
        this.stockHoldService = stockHoldService;
    }

    @PostMapping("/holds")
    public ResponseEntity<StockHoldResponse> holdStock(@Valid @RequestBody StockHoldRequest request) {
        return ResponseEntity.ok(stockHoldService.holdStock(request));
    }

    @PostMapping("/holds/{stockRef}/release")
    public ResponseEntity<StockHoldResponse> releaseStock(@PathVariable String stockRef) {
        return ResponseEntity.ok(stockHoldService.releaseStock(stockRef));
    }

    @GetMapping("/books/{id}")
    public ResponseEntity<InternalBookResponse> getBook(@PathVariable Long id) {
        return ResponseEntity.ok(stockHoldService.getInternalBook(id));
    }
}
