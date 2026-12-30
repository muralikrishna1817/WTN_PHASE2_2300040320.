package com.library.book.dto;

import jakarta.validation.constraints.*;
import java.util.List;

public record BookRequest(
        @NotBlank(message = "ISBN is required")
        @Size(max = 32, message = "ISBN must not exceed 32 characters")
        String isbn,

        @NotBlank(message = "Title is required")
        @Size(max = 220, message = "Title must not exceed 220 characters")
        String title,

        @Size(max = 1500, message = "Description must not exceed 1500 characters")
        String description,

        @Min(value = 1400, message = "Published year must be >= 1400")
        @Max(value = 2100, message = "Published year must be <= 2100")
        Integer publishedYear,

        @NotNull(message = "Total copies is required")
        @Min(value = 0, message = "Total copies must be >= 0")
        Integer totalCopies,

        @NotNull(message = "Category ID is required")
        Long categoryId,

        @NotEmpty(message = "At least one author is required")
        List<Long> authorIds
) {
}
