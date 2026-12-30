package com.library.book;

import com.library.book.dto.BookRequest;
import com.library.book.dto.BookResponse;
import com.library.book.entity.Author;
import com.library.book.entity.Book;
import com.library.book.entity.Category;
import com.library.book.exception.ApiException;
import com.library.book.repository.AuthorRepository;
import com.library.book.repository.BookRepository;
import com.library.book.repository.CategoryRepository;
import com.library.book.service.BookService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookServiceTest {

    @Mock
    private BookRepository bookRepository;
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private AuthorRepository authorRepository;

    private BookService bookService;

    @BeforeEach
    void setUp() {
        bookService = new BookService(bookRepository, categoryRepository, authorRepository);
    }

    @Test
    void createBookSetsAvailableCopiesEqualToTotalCopies() {
        Category cat = new Category("Tech");
        cat.setId(1L);
        Author author = new Author("Ada Lovelace");
        author.setId(2L);

        when(bookRepository.existsByIsbnIgnoreCase("123-456")).thenReturn(false);
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(cat));
        when(authorRepository.findAllById(List.of(2L))).thenReturn(List.of(author));
        when(bookRepository.save(any(Book.class))).thenAnswer(inv -> {
            Book b = inv.getArgument(0);
            b.setId(100L);
            return b;
        });

        BookResponse response = bookService.createBook(
                new BookRequest("123-456", "Computing", "Desc", 2024, 5, 1L, List.of(2L)));

        assertThat(response.id()).isEqualTo(100L);
        assertThat(response.totalCopies()).isEqualTo(5);
        assertThat(response.availableCopies()).isEqualTo(5);
        assertThat(response.active()).isTrue();
    }

    @Test
    void updateBookRejectsTotalCopiesBelowIssuedCount() {
        Category cat = new Category("Tech");
        cat.setId(1L);
        Author author = new Author("Ada");
        author.setId(2L);

        Book existing = new Book();
        existing.setId(10L);
        existing.setIsbn("111-222");
        existing.setTitle("Old Title");
        existing.setTotalCopies(5);
        existing.setAvailableCopies(2); // 3 issued
        existing.setCategory(cat);
        existing.setAuthors(Set.of(author));

        when(bookRepository.findWithDetailsById(10L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> bookService.updateBook(10L,
                new BookRequest("111-222", "New Title", null, 2024, 2, 1L, List.of(2L))))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void softDeleteMarksBookInactive() {
        Book existing = new Book();
        existing.setId(10L);
        existing.setActive(true);
        when(bookRepository.findById(10L)).thenReturn(Optional.of(existing));

        bookService.softDeleteBook(10L);

        assertThat(existing.isActive()).isFalse();
    }
}
