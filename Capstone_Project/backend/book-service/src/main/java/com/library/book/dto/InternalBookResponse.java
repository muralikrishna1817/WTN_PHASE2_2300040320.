package com.library.book.dto;

import com.library.book.entity.Book;

public record InternalBookResponse(
        Long id,
        String isbn,
        String title,
        int totalCopies,
        int availableCopies,
        boolean active
) {
    public static InternalBookResponse from(Book book) {
        return new InternalBookResponse(
                book.getId(),
                book.getIsbn(),
                book.getTitle(),
                book.getTotalCopies(),
                book.getAvailableCopies(),
                book.isActive()
        );
    }
}
