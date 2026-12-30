package com.library.borrow.dto;

import jakarta.validation.constraints.NotNull;

public record ReservationRequest(
        @NotNull(message = "Book ID is required")
        Long bookId
) {
}
