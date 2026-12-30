package com.library.borrow.client;

import java.math.BigDecimal;

public final class ClientDtos {

    private ClientDtos() {
    }

    public record UserStatusDto(Long id, String name, String email, String role, boolean active) {
    }

    public record BookInfoDto(Long id, String isbn, String title, int totalCopies, int availableCopies, boolean active) {
    }

    public record StockHoldRequestDto(String stockRef, Long bookId) {
    }

    public record StockHoldResponseDto(String stockRef, Long bookId, String status, int availableCopies) {
    }

    public record UnpaidFineSummaryDto(Long memberId, BigDecimal unpaidTotal) {
    }

    public record CreateFineRequestDto(
            Long loanId,
            Long memberId,
            String memberEmail,
            String bookTitle,
            int overdueDays,
            BigDecimal amount
    ) {
    }

    public record FineDto(Long id, Long loanId, Long memberId, BigDecimal amount, String status) {
    }

    public record CreateNotificationRequestDto(
            Long memberId,
            String type,
            String message,
            String eventKey
    ) {
    }
}
