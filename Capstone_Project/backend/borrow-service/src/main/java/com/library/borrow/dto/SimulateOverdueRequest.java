package com.library.borrow.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record SimulateOverdueRequest(
        @Min(value = 1, message = "Days overdue must be at least 1")
        @Max(value = 365, message = "Days overdue must not exceed 365")
        int daysOverdue
) {
}
