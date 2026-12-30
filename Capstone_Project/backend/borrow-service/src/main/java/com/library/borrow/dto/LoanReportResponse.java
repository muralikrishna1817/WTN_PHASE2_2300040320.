package com.library.borrow.dto;

public record LoanReportResponse(
        long totalLoans,
        long activeLoans,
        long pendingLoans,
        long returnedLoans,
        long failedLoans,
        long overdueLoans,
        long activeReservations
) {
}
