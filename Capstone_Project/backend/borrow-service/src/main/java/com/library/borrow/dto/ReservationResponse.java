package com.library.borrow.dto;

import com.library.borrow.entity.Reservation;
import com.library.borrow.entity.ReservationStatus;
import java.time.Instant;

public record ReservationResponse(
        Long id,
        Long memberId,
        Long bookId,
        String memberEmail,
        String bookTitle,
        String stockRef,
        ReservationStatus status,
        Instant createdAt,
        Instant expiresAt
) {
    public static ReservationResponse from(Reservation r) {
        return new ReservationResponse(
                r.getId(),
                r.getMemberId(),
                r.getBookId(),
                r.getMemberEmail(),
                r.getBookTitle(),
                r.getStockRef(),
                r.getStatus(),
                r.getCreatedAt(),
                r.getExpiresAt()
        );
    }
}
