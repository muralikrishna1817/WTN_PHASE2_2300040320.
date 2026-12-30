package com.library.borrow.service;

import com.library.borrow.client.ClientDtos;
import com.library.borrow.config.LibraryRulesProperties;
import com.library.borrow.dto.*;
import com.library.borrow.entity.Loan;
import com.library.borrow.entity.LoanStatus;
import com.library.borrow.entity.ReservationStatus;
import com.library.borrow.exception.ApiException;
import com.library.borrow.repository.LoanRepository;
import com.library.borrow.repository.ReservationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class BorrowService {

    private static final Logger log = LoggerFactory.getLogger(BorrowService.class);

    private final LoanRepository loanRepository;
    private final ReservationRepository reservationRepository;
    private final LoanTransactionHelper txHelper;
    private final RemoteServiceGateway remote;
    private final LibraryRulesProperties rules;

    public BorrowService(
            LoanRepository loanRepository,
            ReservationRepository reservationRepository,
            LoanTransactionHelper txHelper,
            RemoteServiceGateway remote,
            LibraryRulesProperties rules) {
        this.loanRepository = loanRepository;
        this.reservationRepository = reservationRepository;
        this.txHelper = txHelper;
        this.remote = remote;
        this.rules = rules;
    }

    public LoanResponse issueLoan(IssueLoanRequest request) {
        ClientDtos.UserStatusDto member = remote.getMemberStatus(request.memberId());
        BigDecimal unpaidFines = remote.getUnpaidFineTotal(request.memberId());
        ClientDtos.BookInfoDto book = remote.getBookInfo(request.bookId());

        LoanTransactionHelper.PreparedLoan prepared = txHelper.prepareLoanUnderMemberLock(member, book, unpaidFines);
        Loan loan = prepared.loan();

        if (prepared.fulfilledReadyReservation()) {
            remote.notifyMember(
                    loan.getMemberId(),
                    "LOAN_ISSUED",
                    "Book \"" + loan.getBookTitle() + "\" issued (from reservation). Due on " + loan.getDueDate() + ".",
                    "loan-issued-" + loan.getId()
            );
            return LoanResponse.from(loan);
        }

        try {
            remote.holdStock(loan.getStockRef(), loan.getBookId());
            Loan activeLoan = txHelper.updateLoanStatus(loan.getId(), LoanStatus.ACTIVE);
            remote.notifyMember(
                    activeLoan.getMemberId(),
                    "LOAN_ISSUED",
                    "Book \"" + activeLoan.getBookTitle() + "\" issued. Due on " + activeLoan.getDueDate() + ".",
                    "loan-issued-" + activeLoan.getId()
            );
            return LoanResponse.from(activeLoan);
        } catch (ApiException ex) {
            if ("OUT_OF_STOCK".equals(ex.getCode()) || "BOOK_NOT_FOUND".equals(ex.getCode())) {
                txHelper.updateLoanStatus(loan.getId(), LoanStatus.FAILED);
                throw ex;
            }
            // Dependency timeout / unavailable: keep loan PENDING with same stockRef so scheduler retries
            log.warn("Loan {} kept PENDING for stockRef={} due to: {}", loan.getId(), loan.getStockRef(), ex.getMessage());
            return LoanResponse.from(loan);
        }
    }

    public LoanResponse returnLoan(Long loanId) {
        LoanTransactionHelper.ReturnOutcome outcome = txHelper.processReturnTransaction(loanId);
        Loan loan = outcome.loan();

        if (outcome.shouldReleaseStock()) {
            try {
                remote.releaseStock(loan.getStockRef());
                txHelper.markStockSynced(loan.getId());
                loan.setStockSynced(true);
            } catch (ApiException ex) {
                log.warn("Deferred stock release for loan {} stockRef={}: {}", loan.getId(), loan.getStockRef(), ex.getMessage());
            }
        } else if (outcome.promotedReservation() != null) {
            var res = outcome.promotedReservation();
            remote.notifyMember(
                    res.getMemberId(),
                    "RESERVATION_READY",
                    "Reserved book \"" + res.getBookTitle() + "\" is now READY for pickup for "
                            + rules.getReservationHoldDays() + " days.",
                    "reservation-ready-" + res.getId()
            );
        }

        if (outcome.daysLate() > 0) {
            try {
                remote.createFine(new ClientDtos.CreateFineRequestDto(
                        loan.getId(),
                        loan.getMemberId(),
                        loan.getMemberEmail(),
                        loan.getBookTitle(),
                        outcome.daysLate(),
                        outcome.fineAmount()
                ));
                txHelper.markFineSynced(loan.getId());
                loan.setFineSynced(true);
            } catch (ApiException ex) {
                log.warn("Deferred fine creation for loan {}: {}", loan.getId(), ex.getMessage());
            }

            remote.notifyMember(
                    loan.getMemberId(),
                    "OVERDUE",
                    "Returned \"" + loan.getBookTitle() + "\" " + outcome.daysLate()
                            + " day(s) late. Fine assessed: Rs " + outcome.fineAmount() + ".",
                    "loan-overdue-" + loan.getId()
            );
        }

        return LoanResponse.from(loan);
    }

    @Transactional
    public LoanResponse renewLoan(Long loanId, Long callerId, String callerRole) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "LOAN_NOT_FOUND",
                        "Loan not found with id " + loanId));

        if ("MEMBER".equals(callerRole) && !loan.getMemberId().equals(callerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "You can only renew your own loans");
        }
        if (loan.getStatus() != LoanStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_LOAN_STATE",
                    "Only ACTIVE loans can be renewed");
        }
        if (LocalDate.now().isAfter(loan.getDueDate())) {
            throw new ApiException(HttpStatus.CONFLICT, "LOAN_OVERDUE",
                    "Overdue loans cannot be renewed");
        }
        if (loan.getRenewCount() >= rules.getMaxRenewals()) {
            throw new ApiException(HttpStatus.CONFLICT, "MAX_RENEWALS_REACHED",
                    "Loan has already been renewed the maximum " + rules.getMaxRenewals() + " time(s)");
        }
        if (reservationRepository.existsByBookIdAndStatus(loan.getBookId(), ReservationStatus.WAITING)) {
            throw new ApiException(HttpStatus.CONFLICT, "BOOK_RESERVED_BY_OTHER",
                    "Cannot renew because another member has reserved this book");
        }

        loan.setRenewCount(loan.getRenewCount() + 1);
        loan.setDueDate(loan.getDueDate().plusDays(rules.getLoanPeriodDays()));
        Loan saved = loanRepository.save(loan);

        remote.notifyMember(
                saved.getMemberId(),
                "DUE_SOON",
                "Loan renewed for \"" + saved.getBookTitle() + "\". New due date: " + saved.getDueDate() + ".",
                "loan-renewed-" + saved.getId() + "-" + saved.getRenewCount()
        );
        return LoanResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public PagedResponse<LoanResponse> getMyLoans(Long memberId, Pageable pageable) {
        Page<LoanResponse> page = loanRepository.findByMemberId(memberId, pageable)
                .map(LoanResponse::from);
        return PagedResponse.from(page);
    }

    @Transactional(readOnly = true)
    public PagedResponse<LoanResponse> listLoans(LoanStatus status, Long memberId, Long bookId, Pageable pageable) {
        Page<LoanResponse> page = loanRepository.findFiltered(status, memberId, bookId, pageable)
                .map(LoanResponse::from);
        return PagedResponse.from(page);
    }

    @Transactional
    public LoanResponse simulateOverdue(Long loanId, int daysOverdue) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "LOAN_NOT_FOUND",
                        "Loan not found with id " + loanId));
        if (loan.getStatus() != LoanStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_LOAN_STATE",
                    "Only ACTIVE loans can be marked overdue");
        }
        loan.setDueDate(LocalDate.now().minusDays(daysOverdue));
        Loan saved = loanRepository.save(loan);

        remote.notifyMember(
                saved.getMemberId(),
                "OVERDUE",
                "Reminder: \"" + saved.getBookTitle() + "\" is " + daysOverdue + " day(s) overdue.",
                "loan-overdue-reminder-" + saved.getId() + "-" + saved.getDueDate()
        );
        return LoanResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public LoanReportResponse getLoanReport() {
        return new LoanReportResponse(
                loanRepository.count(),
                loanRepository.countByStatus(LoanStatus.ACTIVE),
                loanRepository.countByStatus(LoanStatus.PENDING),
                loanRepository.countByStatus(LoanStatus.RETURNED),
                loanRepository.countByStatus(LoanStatus.FAILED),
                loanRepository.countByStatusAndDueDateBefore(LoanStatus.ACTIVE, LocalDate.now()),
                reservationRepository.countByStatusIn(List.of(ReservationStatus.WAITING, ReservationStatus.READY))
        );
    }
}
