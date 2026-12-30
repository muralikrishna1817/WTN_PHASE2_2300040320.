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
@RequestMapping("/api/categories")
public class CategoryController {

    private final BookService bookService;

    public CategoryController(BookService bookService) {
        this.bookService = bookService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('MEMBER','LIBRARIAN','ADMIN')")
    public ResponseEntity<List<IdNameDto>> listCategories() {
        return ResponseEntity.ok(bookService.listCategories());
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
    public ResponseEntity<IdNameDto> createCategory(@Valid @RequestBody CreateNameRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bookService.createCategory(request));
    }
}
