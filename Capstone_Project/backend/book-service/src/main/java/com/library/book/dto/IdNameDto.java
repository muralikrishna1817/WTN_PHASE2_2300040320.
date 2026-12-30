package com.library.book.dto;

import com.library.book.entity.Author;
import com.library.book.entity.Category;

public record IdNameDto(Long id, String name) {
    public static IdNameDto from(Category category) {
        return new IdNameDto(category.getId(), category.getName());
    }

    public static IdNameDto from(Author author) {
        return new IdNameDto(author.getId(), author.getName());
    }
}
