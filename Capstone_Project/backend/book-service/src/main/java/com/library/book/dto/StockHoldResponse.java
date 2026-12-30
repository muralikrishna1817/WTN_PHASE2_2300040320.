package com.library.book.dto;

import com.library.book.entity.HoldStatus;

public record StockHoldResponse(
        String stockRef,
        Long bookId,
        HoldStatus status,
        int availableCopies
) {
}
