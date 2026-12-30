package com.library.borrow.dto;

import com.library.borrow.entity.Loan;
import com.library.borrow.entity.LoanStatus;
import java.time.Instant;
import java.time.LocalDate;

public record LoanResponse(
        Long id,
        Long memberId,
        Long bookId,
        String memberName,
        String memberEmail,
        String bookTitle,
        String stockRef,
        LocalDate issuedAt,
        LocalDate dueDate,
        LocalDate returnedAt,
        int renewCount,
        LoanStatus status,
        boolean overdue,
        boolean fineSynced,
        boolean stockSynced,
        Instant createdAt
) {
    public static LoanResponse from(Loan loan) {
        boolean isOverdue = loan.getStatus() == LoanStatus.ACTIVE
                && LocalDate.now().isAfter(loan.getDueDate());
        return new LoanResponse(
                loan.getId(),
                loan.getMemberId(),
                loan.getBookId(),
                loan.getMemberName(),
                loan.getMemberEmail(),
                loan.getBookTitle(),
                loan.getStockRef(),
                loan.getIssuedAt(),
                loan.getDueDate(),
                loan.getReturnedAt(),
                loan.getRenewCount(),
                loan.getStatus(),
                isOverdue,
                loan.isFineSynced(),
                loan.isStockSynced(),
                loan.getCreatedAt()
        );
    }
}
