package com.library.fine.dto;

import java.math.BigDecimal;

public record FineReportResponse(
        long totalFinesCount,
        long unpaidFinesCount,
        long paidFinesCount,
        BigDecimal totalUnpaidAmount,
        BigDecimal totalCollectedAmount
) {
}
