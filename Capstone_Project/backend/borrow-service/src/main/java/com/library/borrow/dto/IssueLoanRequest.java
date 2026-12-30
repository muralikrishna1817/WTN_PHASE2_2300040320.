package com.library.borrow.dto;

import jakarta.validation.constraints.NotNull;

public record IssueLoanRequest(
        @NotNull(message = "Member ID is required")
        Long memberId,

        @NotNull(message = "Book ID is required")
        Long bookId
) {
}
