package com.library.book.dto;

import com.library.book.entity.Book;
import java.time.Instant;
import java.util.List;

public record BookResponse(
        Long id,
        String isbn,
        String title,
        String description,
        Integer publishedYear,
        int totalCopies,
        int availableCopies,
        boolean active,
        IdNameDto category,
        List<IdNameDto> authors,
        Instant createdAt
) {
    public static BookResponse from(Book book) {
        return new BookResponse(
                book.getId(),
                book.getIsbn(),
                book.getTitle(),
                book.getDescription(),
                book.getPublishedYear(),
                book.getTotalCopies(),
                book.getAvailableCopies(),
                book.isActive(),
                IdNameDto.from(book.getCategory()),
                book.getAuthors().stream().map(IdNameDto::from).toList(),
                book.getCreatedAt()
        );
    }
}
