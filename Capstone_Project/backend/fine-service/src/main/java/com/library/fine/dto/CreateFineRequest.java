package com.library.fine.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record CreateFineRequest(
        @NotNull Long loanId,
        @NotNull Long memberId,
        @NotBlank String memberEmail,
        @NotBlank String bookTitle,
        @Min(1) int overdueDays,
        @NotNull @DecimalMin("0.01") BigDecimal amount
) {
}
