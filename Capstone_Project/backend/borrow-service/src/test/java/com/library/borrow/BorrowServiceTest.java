package com.library.borrow;

import com.library.borrow.client.ClientDtos;
import com.library.borrow.dto.IssueLoanRequest;
import com.library.borrow.dto.LoanResponse;
import com.library.borrow.entity.Loan;
import com.library.borrow.entity.LoanStatus;
import com.library.borrow.entity.Reservation;
import com.library.borrow.entity.ReservationStatus;
import com.library.borrow.exception.ApiException;
import com.library.borrow.repository.LoanRepository;
import com.library.borrow.repository.ReservationRepository;
import com.library.borrow.service.BorrowService;
import com.library.borrow.service.LoanSyncScheduler;
import com.library.borrow.service.RemoteServiceGateway;
import com.library.borrow.service.ReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("test")
class BorrowServiceTest {

    @Autowired
    private BorrowService borrowService;

    @Autowired
    private ReservationService reservationService;

    @Autowired
    private LoanSyncScheduler scheduler;

    @Autowired
    private LoanRepository loanRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @MockitoBean
    private RemoteServiceGateway remote;

    @BeforeEach
    void cleanDb() {
        reservationRepository.deleteAll();
        loanRepository.deleteAll();
        reset(remote);
    }

    @Test
    void issueReturnAndOverdueFineFlow() {
        when(remote.getMemberStatus(10L)).thenReturn(
                new ClientDtos.UserStatusDto(10L, "Alice", "alice@library.com", "MEMBER", true));
        when(remote.getUnpaidFineTotal(10L)).thenReturn(BigDecimal.ZERO);
        when(remote.getBookInfo(5L)).thenReturn(
                new ClientDtos.BookInfoDto(5L, "978-1", "Clean Code", 3, 3, true));
        when(remote.holdStock(anyString(), eq(5L))).thenReturn(
                new ClientDtos.StockHoldResponseDto("ref", 5L, "HELD", 2));

        LoanResponse issued = borrowService.issueLoan(new IssueLoanRequest(10L, 5L));
        assertThat(issued.status()).isEqualTo(LoanStatus.ACTIVE);
        assertThat(issued.dueDate()).isEqualTo(LocalDate.now().plusDays(14));

        // Simulate 4 days overdue and return
        borrowService.simulateOverdue(issued.id(), 4);
        LoanResponse returned = borrowService.returnLoan(issued.id());

        assertThat(returned.status()).isEqualTo(LoanStatus.RETURNED);
        assertThat(returned.stockSynced()).isTrue();
        assertThat(returned.fineSynced()).isTrue();

        verify(remote).releaseStock(issued.stockRef());
        verify(remote).createFine(argThat(req ->
                req.loanId().equals(issued.id())
                        && req.overdueDays() == 4
                        && req.amount().compareTo(new BigDecimal("20.00")) == 0));
    }

    @Test
    void blocksIssueWhenMemberHasThreeActiveLoans() {
        when(remote.getMemberStatus(11L)).thenReturn(
                new ClientDtos.UserStatusDto(11L, "Bob", "bob@library.com", "MEMBER", true));
        when(remote.getUnpaidFineTotal(11L)).thenReturn(BigDecimal.ZERO);
        when(remote.holdStock(anyString(), anyLong())).thenReturn(
                new ClientDtos.StockHoldResponseDto("ref", 1L, "HELD", 1));

        for (long bookId = 1; bookId <= 3; bookId++) {
            when(remote.getBookInfo(bookId)).thenReturn(
                    new ClientDtos.BookInfoDto(bookId, "isbn-" + bookId, "Book " + bookId, 2, 2, true));
            borrowService.issueLoan(new IssueLoanRequest(11L, bookId));
        }

        when(remote.getBookInfo(4L)).thenReturn(
                new ClientDtos.BookInfoDto(4L, "isbn-4", "Book 4", 2, 2, true));

        assertThatThrownBy(() -> borrowService.issueLoan(new IssueLoanRequest(11L, 4L)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("MAX_ACTIVE_LOANS_REACHED"));
    }

    @Test
    void blocksIssueWhenUnpaidFinesExceed100() {
        when(remote.getMemberStatus(12L)).thenReturn(
                new ClientDtos.UserStatusDto(12L, "Charlie", "charlie@library.com", "MEMBER", true));
        when(remote.getUnpaidFineTotal(12L)).thenReturn(new BigDecimal("105.00"));
        when(remote.getBookInfo(1L)).thenReturn(
                new ClientDtos.BookInfoDto(1L, "isbn-1", "Book 1", 2, 2, true));

        assertThatThrownBy(() -> borrowService.issueLoan(new IssueLoanRequest(12L, 1L)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("UNPAID_FINES_EXCEEDED"));
    }

    @Test
    void timeoutKeepsLoanPendingAndSchedulerRetriesWithSameStockRef() {
        when(remote.getMemberStatus(13L)).thenReturn(
                new ClientDtos.UserStatusDto(13L, "Alice", "alice@library.com", "MEMBER", true));
        when(remote.getUnpaidFineTotal(13L)).thenReturn(BigDecimal.ZERO);
        when(remote.getBookInfo(7L)).thenReturn(
                new ClientDtos.BookInfoDto(7L, "isbn-7", "Dune", 1, 1, true));
        when(remote.holdStock(anyString(), eq(7L)))
                .thenThrow(new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "BOOK_HOLD_PENDING", "Timeout"))
                .thenReturn(new ClientDtos.StockHoldResponseDto("ok", 7L, "HELD", 0));

        LoanResponse pending = borrowService.issueLoan(new IssueLoanRequest(13L, 7L));
        assertThat(pending.status()).isEqualTo(LoanStatus.PENDING);

        scheduler.retryPendingLoans();

        Loan updated = loanRepository.findById(pending.id()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(LoanStatus.ACTIVE);
        verify(remote, times(2)).holdStock(pending.stockRef(), 7L);
    }

    @Test
    void renewBlockedWhenWaitingReservationExistsAndAllowedOnceOtherwise() {
        when(remote.getMemberStatus(14L)).thenReturn(
                new ClientDtos.UserStatusDto(14L, "Alice", "alice@library.com", "MEMBER", true));
        when(remote.getUnpaidFineTotal(14L)).thenReturn(BigDecimal.ZERO);
        when(remote.getBookInfo(8L)).thenReturn(
                new ClientDtos.BookInfoDto(8L, "isbn-8", "Sapiens", 1, 1, true));
        when(remote.holdStock(anyString(), eq(8L))).thenReturn(
                new ClientDtos.StockHoldResponseDto("ref", 8L, "HELD", 0));

        LoanResponse loan = borrowService.issueLoan(new IssueLoanRequest(14L, 8L));

        // First renew succeeds
        LoanResponse renewed = borrowService.renewLoan(loan.id(), 14L, "MEMBER");
        assertThat(renewed.renewCount()).isEqualTo(1);
        assertThat(renewed.dueDate()).isEqualTo(loan.dueDate().plusDays(14));

        // Second renew fails
        assertThatThrownBy(() -> borrowService.renewLoan(loan.id(), 14L, "MEMBER"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("MAX_RENEWALS_REACHED"));

        // Reservation blocks renewal on a fresh loan
        when(remote.getMemberStatus(15L)).thenReturn(
                new ClientDtos.UserStatusDto(15L, "Bob", "bob@library.com", "MEMBER", true));
        when(remote.getUnpaidFineTotal(15L)).thenReturn(BigDecimal.ZERO);
        when(remote.getBookInfo(9L)).thenReturn(
                new ClientDtos.BookInfoDto(9L, "isbn-9", "Cosmos", 1, 1, true));
        when(remote.holdStock(anyString(), eq(9L))).thenReturn(
                new ClientDtos.StockHoldResponseDto("ref2", 9L, "HELD", 0));

        LoanResponse secondLoan = borrowService.issueLoan(new IssueLoanRequest(15L, 9L));

        when(remote.getBookInfo(9L)).thenReturn(
                new ClientDtos.BookInfoDto(9L, "isbn-9", "Cosmos", 1, 0, true));
        reservationService.createReservation(16L, "charlie@library.com", 9L);

        assertThatThrownBy(() -> borrowService.renewLoan(secondLoan.id(), 15L, "MEMBER"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("BOOK_RESERVED_BY_OTHER"));
    }

    @Test
    void returnTransfersStockRefToOldestWaitingReservationAndExpiryReleasesIfNone() {
        when(remote.getMemberStatus(20L)).thenReturn(
                new ClientDtos.UserStatusDto(20L, "Alice", "alice@library.com", "MEMBER", true));
        when(remote.getUnpaidFineTotal(20L)).thenReturn(BigDecimal.ZERO);
        when(remote.getBookInfo(30L)).thenReturn(
                new ClientDtos.BookInfoDto(30L, "isbn-30", "Dune", 1, 1, true));
        when(remote.holdStock(anyString(), eq(30L))).thenReturn(
                new ClientDtos.StockHoldResponseDto("ref", 30L, "HELD", 0));

        LoanResponse loan = borrowService.issueLoan(new IssueLoanRequest(20L, 30L));

        when(remote.getBookInfo(30L)).thenReturn(
                new ClientDtos.BookInfoDto(30L, "isbn-30", "Dune", 1, 0, true));
        var res = reservationService.createReservation(21L, "bob@library.com", 30L);

        LoanResponse returned = borrowService.returnLoan(loan.id());
        assertThat(returned.stockSynced()).isTrue();
        verify(remote, never()).releaseStock(anyString());

        Reservation ready = reservationRepository.findById(res.id()).orElseThrow();
        assertThat(ready.getStatus()).isEqualTo(ReservationStatus.READY);
        assertThat(ready.getStockRef()).isEqualTo(loan.stockRef());

        // Simulate expiry of READY hold -> releases stock since nobody else is waiting
        ready.setExpiresAt(Instant.now().minus(1, ChronoUnit.HOURS));
        reservationRepository.save(ready);

        reservationService.expireReadyReservations();

        Reservation expired = reservationRepository.findById(res.id()).orElseThrow();
        assertThat(expired.getStatus()).isEqualTo(ReservationStatus.EXPIRED);
        verify(remote).releaseStock(loan.stockRef());
    }
}
