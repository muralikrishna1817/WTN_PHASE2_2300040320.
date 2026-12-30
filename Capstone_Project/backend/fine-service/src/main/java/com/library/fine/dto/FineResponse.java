package com.library.fine.dto;

import com.library.fine.entity.Fine;
import com.library.fine.entity.FineStatus;
import java.math.BigDecimal;
import java.time.Instant;

public record FineResponse(
        Long id,
        Long loanId,
        Long memberId,
        String memberEmail,
        String bookTitle,
        int overdueDays,
        BigDecimal amount,
        FineStatus status,
        Instant createdAt,
        Instant paidAt,
        String paymentReference
) {
    public static FineResponse from(Fine f) {
        return new FineResponse(
                f.getId(),
                f.getLoanId(),
                f.getMemberId(),
                f.getMemberEmail(),
                f.getBookTitle(),
                f.getOverdueDays(),
                f.getAmount(),
                f.getStatus(),
                f.getCreatedAt(),
                f.getPaidAt(),
                f.getPaymentReference()
        );
    }
}
