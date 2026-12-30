package com.library.book.service;

import com.library.book.dto.InternalBookResponse;
import com.library.book.dto.StockHoldRequest;
import com.library.book.dto.StockHoldResponse;
import com.library.book.entity.Book;
import com.library.book.entity.HoldStatus;
import com.library.book.entity.StockHold;
import com.library.book.exception.ApiException;
import com.library.book.repository.BookRepository;
import com.library.book.repository.StockHoldRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

@Service
public class StockHoldService {

    private final BookRepository bookRepository;
    private final StockHoldRepository stockHoldRepository;

    public StockHoldService(BookRepository bookRepository, StockHoldRepository stockHoldRepository) {
        this.bookRepository = bookRepository;
        this.stockHoldRepository = stockHoldRepository;
    }

    @Transactional
    public StockHoldResponse holdStock(StockHoldRequest request) {
        Optional<StockHold> existing = stockHoldRepository.findByStockRef(request.stockRef());
        if (existing.isPresent()) {
            StockHold hold = existing.get();
            if (hold.getStatus() == HoldStatus.RELEASED) {
                throw new ApiException(HttpStatus.CONFLICT, "HOLD_ALREADY_RELEASED",
                        "Stock reference was already released: " + request.stockRef());
            }
            Book book = findBookOrThrow(hold.getBookId());
            return new StockHoldResponse(hold.getStockRef(), hold.getBookId(), hold.getStatus(), book.getAvailableCopies());
        }

        Book book = findBookOrThrow(request.bookId());
        if (!book.isActive()) {
            throw new ApiException(HttpStatus.CONFLICT, "BOOK_INACTIVE",
                    "Book is inactive and cannot be issued");
        }

        int updated = bookRepository.decrementAvailableCopies(request.bookId());
        if (updated == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "OUT_OF_STOCK",
                    "No available copies left for book " + request.bookId());
        }

        StockHold savedHold = stockHoldRepository.save(
                new StockHold(request.stockRef(), request.bookId(), HoldStatus.HELD));

        Book updatedBook = findBookOrThrow(request.bookId());
        return new StockHoldResponse(
                savedHold.getStockRef(),
                savedHold.getBookId(),
                savedHold.getStatus(),
                updatedBook.getAvailableCopies()
        );
    }

    @Transactional
    public StockHoldResponse releaseStock(String stockRef) {
        StockHold hold = stockHoldRepository.findByStockRef(stockRef)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STOCK_HOLD_NOT_FOUND",
                        "Stock hold not found for ref " + stockRef));

        if (hold.getStatus() == HoldStatus.RELEASED) {
            Book book = findBookOrThrow(hold.getBookId());
            return new StockHoldResponse(hold.getStockRef(), hold.getBookId(), hold.getStatus(), book.getAvailableCopies());
        }

        hold.setStatus(HoldStatus.RELEASED);
        hold.setReleasedAt(Instant.now());
        stockHoldRepository.save(hold);

        bookRepository.incrementAvailableCopies(hold.getBookId());
        Book updatedBook = findBookOrThrow(hold.getBookId());
        return new StockHoldResponse(
                hold.getStockRef(),
                hold.getBookId(),
                hold.getStatus(),
                updatedBook.getAvailableCopies()
        );
    }

    @Transactional(readOnly = true)
    public InternalBookResponse getInternalBook(Long bookId) {
        return InternalBookResponse.from(findBookOrThrow(bookId));
    }

    private Book findBookOrThrow(Long bookId) {
        return bookRepository.findById(bookId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BOOK_NOT_FOUND",
                        "Book not found with id " + bookId));
    }
}
