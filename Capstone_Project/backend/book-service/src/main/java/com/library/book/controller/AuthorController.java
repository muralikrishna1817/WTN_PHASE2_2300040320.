package com.library.book.controller;

import com.library.book.dto.CreateNameRequest;
import com.library.book.dto.IdNameDto;
import com.library.book.service.BookService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/authors")
public class AuthorController {

    private final BookService bookService;

    public AuthorController(BookService bookService) {
        this.bookService = bookService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('MEMBER','LIBRARIAN','ADMIN')")
    public ResponseEntity<List<IdNameDto>> listAuthors() {
        return ResponseEntity.ok(bookService.listAuthors());
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
    public ResponseEntity<IdNameDto> createAuthor(@Valid @RequestBody CreateNameRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bookService.createAuthor(request));
    }
}
