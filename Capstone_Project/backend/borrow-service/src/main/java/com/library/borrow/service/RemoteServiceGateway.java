package com.library.borrow.service;

import com.library.borrow.client.*;
import com.library.borrow.exception.ApiException;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class RemoteServiceGateway {

    private static final Logger log = LoggerFactory.getLogger(RemoteServiceGateway.class);

    private final AuthClient authClient;
    private final BookClient bookClient;
    private final FineClient fineClient;
    private final NotificationClient notificationClient;

    public RemoteServiceGateway(
            AuthClient authClient,
            BookClient bookClient,
            FineClient fineClient,
            NotificationClient notificationClient) {
        this.authClient = authClient;
        this.bookClient = bookClient;
        this.fineClient = fineClient;
        this.notificationClient = notificationClient;
    }

    @CircuitBreaker(name = "authService", fallbackMethod = "authFallback")
    public ClientDtos.UserStatusDto getMemberStatus(Long memberId) {
        try {
            return authClient.getUserStatus(memberId);
        } catch (FeignException.NotFound ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, "MEMBER_NOT_FOUND",
                    "Member not found with id " + memberId);
        }
    }

    @CircuitBreaker(name = "bookService", fallbackMethod = "bookInfoFallback")
    public ClientDtos.BookInfoDto getBookInfo(Long bookId) {
        try {
            return bookClient.getBook(bookId);
        } catch (FeignException.NotFound ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, "BOOK_NOT_FOUND",
                    "Book not found with id " + bookId);
        }
    }

    @CircuitBreaker(name = "bookService", fallbackMethod = "holdStockFallback")
    public ClientDtos.StockHoldResponseDto holdStock(String stockRef, Long bookId) {
        try {
            return bookClient.holdStock(new ClientDtos.StockHoldRequestDto(stockRef, bookId));
        } catch (FeignException.Conflict ex) {
            throw new ApiException(HttpStatus.CONFLICT, "OUT_OF_STOCK",
                    "No available copies left for book " + bookId);
        } catch (FeignException.NotFound ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, "BOOK_NOT_FOUND",
                    "Book not found with id " + bookId);
        }
    }

    @CircuitBreaker(name = "bookService", fallbackMethod = "releaseStockFallback")
    public void releaseStock(String stockRef) {
        try {
            bookClient.releaseStock(stockRef);
        } catch (FeignException.NotFound ex) {
            log.warn("Stock hold {} not found during release; skipping further retries", stockRef);
        }
    }

    @CircuitBreaker(name = "fineService", fallbackMethod = "unpaidTotalFallback")
    public BigDecimal getUnpaidFineTotal(Long memberId) {
        ClientDtos.UnpaidFineSummaryDto summary = fineClient.getUnpaidTotal(memberId);
        return summary != null && summary.unpaidTotal() != null ? summary.unpaidTotal() : BigDecimal.ZERO;
    }

    @CircuitBreaker(name = "fineService", fallbackMethod = "createFineFallback")
    public void createFine(ClientDtos.CreateFineRequestDto request) {
        fineClient.createFine(request);
    }

    @CircuitBreaker(name = "notificationService", fallbackMethod = "notificationFallback")
    public void notifyMember(Long memberId, String type, String message, String eventKey) {
        notificationClient.sendNotification(
                new ClientDtos.CreateNotificationRequestDto(memberId, type, message, eventKey));
    }

    @SuppressWarnings("unused")
    private ClientDtos.UserStatusDto authFallback(Long memberId, Throwable ex) {
        if (ex instanceof ApiException apiEx) {
            throw apiEx;
        }
        log.error("auth-service unavailable while checking member {}: {}", memberId, ex.getMessage());
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "DEPENDENCY_UNAVAILABLE",
                "Auth service is currently unavailable; cannot issue loan");
    }

    @SuppressWarnings("unused")
    private ClientDtos.BookInfoDto bookInfoFallback(Long bookId, Throwable ex) {
        if (ex instanceof ApiException apiEx) {
            throw apiEx;
        }
        log.error("book-service unavailable while fetching book {}: {}", bookId, ex.getMessage());
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "DEPENDENCY_UNAVAILABLE",
                "Book service is currently unavailable");
    }

    @SuppressWarnings("unused")
    private ClientDtos.StockHoldResponseDto holdStockFallback(String stockRef, Long bookId, Throwable ex) {
        if (ex instanceof ApiException apiEx) {
            throw apiEx;
        }
        log.warn("book-service hold failed/timed out for stockRef={} bookId={}: {}", stockRef, bookId, ex.getMessage());
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "BOOK_HOLD_PENDING",
                "Book service temporarily unavailable; loan kept PENDING for automatic retry");
    }

    @SuppressWarnings("unused")
    private void releaseStockFallback(String stockRef, Throwable ex) {
        if (ex instanceof ApiException apiEx) {
            throw apiEx;
        }
        log.warn("book-service release failed for stockRef={}: {}", stockRef, ex.getMessage());
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "BOOK_RELEASE_PENDING",
                "Book service unavailable during stock release; scheduled job will retry");
    }

    @SuppressWarnings("unused")
    private BigDecimal unpaidTotalFallback(Long memberId, Throwable ex) {
        if (ex instanceof ApiException apiEx) {
            throw apiEx;
        }
        log.error("fine-service unavailable while checking fines for member {}: {}", memberId, ex.getMessage());
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "DEPENDENCY_UNAVAILABLE",
                "Fine service is currently unavailable; cannot issue loan");
    }

    @SuppressWarnings("unused")
    private void createFineFallback(ClientDtos.CreateFineRequestDto request, Throwable ex) {
        if (ex instanceof ApiException apiEx) {
            throw apiEx;
        }
        log.warn("fine-service unavailable while creating fine for loan {}: {}", request.loanId(), ex.getMessage());
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "FINE_SYNC_PENDING",
                "Fine service unavailable; scheduled job will sync fine");
    }

    @SuppressWarnings("unused")
    private void notificationFallback(Long memberId, String type, String message, String eventKey, Throwable ex) {
        log.warn("notification-service unavailable (non-blocking) for member={} eventKey={}: {}",
                memberId, eventKey, ex.getMessage());
    }
}
