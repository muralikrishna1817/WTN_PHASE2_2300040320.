package com.library.book.service;

import com.library.book.dto.*;
import com.library.book.entity.Author;
import com.library.book.entity.Book;
import com.library.book.entity.Category;
import com.library.book.exception.ApiException;
import com.library.book.repository.AuthorRepository;
import com.library.book.repository.BookRepository;
import com.library.book.repository.CategoryRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class BookService {

    private final BookRepository bookRepository;
    private final CategoryRepository categoryRepository;
    private final AuthorRepository authorRepository;

    public BookService(
            BookRepository bookRepository,
            CategoryRepository categoryRepository,
            AuthorRepository authorRepository) {
        this.bookRepository = bookRepository;
        this.categoryRepository = categoryRepository;
        this.authorRepository = authorRepository;
    }

    @Transactional(readOnly = true)
    public PagedResponse<BookResponse> searchBooks(
            String query,
            Long categoryId,
            Long authorId,
            boolean availableOnly,
            boolean includeInactive,
            Pageable pageable) {
        Page<BookResponse> page = bookRepository
                .searchBooks(query, categoryId, authorId, availableOnly, includeInactive, pageable)
                .map(BookResponse::from);
        return PagedResponse.from(page);
    }

    @Transactional(readOnly = true)
    public BookResponse getBook(Long id) {
        Book book = bookRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BOOK_NOT_FOUND",
                        "Book not found with id " + id));
        return BookResponse.from(book);
    }

    @Transactional
    public BookResponse createBook(BookRequest request) {
        String normalizedIsbn = request.isbn().trim();
        if (bookRepository.existsByIsbnIgnoreCase(normalizedIsbn)) {
            throw new ApiException(HttpStatus.CONFLICT, "ISBN_ALREADY_EXISTS",
                    "A book with ISBN " + normalizedIsbn + " already exists");
        }

        Category category = findCategoryOrThrow(request.categoryId());
        Set<Author> authors = findAuthorsOrThrow(request.authorIds());

        Book book = new Book();
        book.setIsbn(normalizedIsbn);
        book.setTitle(request.title().trim());
        book.setDescription(request.description() != null ? request.description().trim() : null);
        book.setPublishedYear(request.publishedYear());
        book.setTotalCopies(request.totalCopies());
        book.setAvailableCopies(request.totalCopies());
        book.setActive(true);
        book.setCategory(category);
        book.setAuthors(authors);

        return BookResponse.from(bookRepository.save(book));
    }

    @Transactional
    public BookResponse updateBook(Long id, BookRequest request) {
        Book book = bookRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BOOK_NOT_FOUND",
                        "Book not found with id " + id));

        String normalizedIsbn = request.isbn().trim();
        if (!book.getIsbn().equalsIgnoreCase(normalizedIsbn)
                && bookRepository.existsByIsbnIgnoreCase(normalizedIsbn)) {
            throw new ApiException(HttpStatus.CONFLICT, "ISBN_ALREADY_EXISTS",
                    "A book with ISBN " + normalizedIsbn + " already exists");
        }

        int issuedCopies = book.getTotalCopies() - book.getAvailableCopies();
        if (request.totalCopies() < issuedCopies) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STOCK_ADJUSTMENT",
                    "Total copies (" + request.totalCopies() + ") cannot be less than currently issued copies (" + issuedCopies + ")");
        }

        book.setIsbn(normalizedIsbn);
        book.setTitle(request.title().trim());
        book.setDescription(request.description() != null ? request.description().trim() : null);
        book.setPublishedYear(request.publishedYear());
        book.setTotalCopies(request.totalCopies());
        book.setAvailableCopies(request.totalCopies() - issuedCopies);
        book.setCategory(findCategoryOrThrow(request.categoryId()));
        book.setAuthors(findAuthorsOrThrow(request.authorIds()));

        return BookResponse.from(bookRepository.save(book));
    }

    @Transactional
    public void softDeleteBook(Long id) {
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BOOK_NOT_FOUND",
                        "Book not found with id " + id));
        book.setActive(false);
        bookRepository.save(book);
    }

    @Transactional(readOnly = true)
    public List<IdNameDto> listCategories() {
        return categoryRepository.findAll().stream().map(IdNameDto::from).toList();
    }

    @Transactional
    public IdNameDto createCategory(CreateNameRequest request) {
        String name = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new ApiException(HttpStatus.CONFLICT, "CATEGORY_ALREADY_EXISTS",
                    "Category already exists: " + name);
        }
        return IdNameDto.from(categoryRepository.save(new Category(name)));
    }

    @Transactional(readOnly = true)
    public List<IdNameDto> listAuthors() {
        return authorRepository.findAll().stream().map(IdNameDto::from).toList();
    }

    @Transactional
    public IdNameDto createAuthor(CreateNameRequest request) {
        String name = request.name().trim();
        if (authorRepository.existsByNameIgnoreCase(name)) {
            throw new ApiException(HttpStatus.CONFLICT, "AUTHOR_ALREADY_EXISTS",
                    "Author already exists: " + name);
        }
        return IdNameDto.from(authorRepository.save(new Author(name)));
    }

    private Category findCategoryOrThrow(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CATEGORY_NOT_FOUND",
                        "Category not found with id " + categoryId));
    }

    private Set<Author> findAuthorsOrThrow(List<Long> authorIds) {
        List<Author> authors = authorRepository.findAllById(authorIds);
        if (authors.size() != new LinkedHashSet<>(authorIds).size()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "AUTHOR_NOT_FOUND",
                    "One or more authors were not found");
        }
        return new LinkedHashSet<>(authors);
    }
}
