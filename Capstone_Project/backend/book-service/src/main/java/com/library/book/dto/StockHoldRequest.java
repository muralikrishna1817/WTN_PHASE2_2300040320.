package com.library.book.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record StockHoldRequest(
        @NotBlank(message = "Stock reference is required")
        String stockRef,

        @NotNull(message = "Book ID is required")
        Long bookId
) {
}
