package com.library.borrow.service;

import com.library.borrow.client.ClientDtos;
import com.library.borrow.config.LibraryRulesProperties;
import com.library.borrow.entity.Loan;
import com.library.borrow.entity.LoanStatus;
import com.library.borrow.entity.Reservation;
import com.library.borrow.entity.ReservationStatus;
import com.library.borrow.exception.ApiException;
import com.library.borrow.repository.LoanRepository;
import com.library.borrow.repository.MemberLockRepository;
import com.library.borrow.repository.ReservationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class LoanTransactionHelper {

    private final LoanRepository loanRepository;
    private final ReservationRepository reservationRepository;
    private final MemberLockRepository memberLockRepository;
    private final MemberLockHelper memberLockHelper;
    private final LibraryRulesProperties rules;

    public LoanTransactionHelper(
            LoanRepository loanRepository,
            ReservationRepository reservationRepository,
            MemberLockRepository memberLockRepository,
            MemberLockHelper memberLockHelper,
            LibraryRulesProperties rules) {
        this.loanRepository = loanRepository;
        this.reservationRepository = reservationRepository;
        this.memberLockRepository = memberLockRepository;
        this.memberLockHelper = memberLockHelper;
        this.rules = rules;
    }

    public record PreparedLoan(Loan loan, boolean fulfilledReadyReservation) {
    }

    public record ReturnOutcome(Loan loan, boolean shouldReleaseStock, Reservation promotedReservation, int daysLate, BigDecimal fineAmount) {
    }

    @Transactional
    public PreparedLoan prepareLoanUnderMemberLock(
            ClientDtos.UserStatusDto member,
            ClientDtos.BookInfoDto book,
            BigDecimal unpaidFines) {

        memberLockHelper.ensureLockRowExists(member.id());
        memberLockRepository.findByMemberIdForUpdate(member.id());

        if (!"MEMBER".equalsIgnoreCase(member.role())) {
            throw new ApiException(HttpStatus.CONFLICT, "NOT_A_MEMBER",
                    "Loans can only be issued to MEMBER accounts");
        }
        if (!member.active()) {
            throw new ApiException(HttpStatus.CONFLICT, "MEMBER_INACTIVE",
                    "Member account is deactivated and cannot borrow books");
        }
        if (!book.active()) {
            throw new ApiException(HttpStatus.CONFLICT, "BOOK_INACTIVE",
                    "Book is inactive and cannot be issued");
        }
        if (unpaidFines.compareTo(rules.getMaxUnpaidFine()) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "UNPAID_FINES_EXCEEDED",
                    "Unpaid fines (Rs " + unpaidFines + ") exceed the maximum allowed Rs " + rules.getMaxUnpaidFine());
        }

        List<LoanStatus> openStatuses = List.of(LoanStatus.ACTIVE, LoanStatus.PENDING);
        long currentLoans = loanRepository.countByMemberIdAndStatusIn(member.id(), openStatuses);
        if (currentLoans >= rules.getMaxActiveLoans()) {
            throw new ApiException(HttpStatus.CONFLICT, "MAX_ACTIVE_LOANS_REACHED",
                    "Member already has " + currentLoans + " active/pending loans (max " + rules.getMaxActiveLoans() + ")");
        }

        if (loanRepository.existsByMemberIdAndBookIdAndStatusIn(member.id(), book.id(), openStatuses)) {
            throw new ApiException(HttpStatus.CONFLICT, "DUPLICATE_ACTIVE_LOAN",
                    "Member already has an active or pending loan for this book");
        }

        Optional<Reservation> readyResOpt = reservationRepository
                .findFirstByMemberIdAndBookIdAndStatusOrderByCreatedAtAsc(
                        member.id(), book.id(), ReservationStatus.READY);

        LocalDate today = LocalDate.now();
        Loan loan = new Loan();
        loan.setMemberId(member.id());
        loan.setBookId(book.id());
        loan.setMemberName(member.name());
        loan.setMemberEmail(member.email());
        loan.setBookTitle(book.title());
        loan.setIssuedAt(today);
        loan.setDueDate(today.plusDays(rules.getLoanPeriodDays()));
        loan.setRenewCount(0);
        loan.setFineSynced(false);
        loan.setStockSynced(false);

        if (readyResOpt.isPresent()) {
            Reservation readyRes = readyResOpt.get();
            if (readyRes.getExpiresAt() == null || readyRes.getExpiresAt().isAfter(Instant.now())) {
                readyRes.setStatus(ReservationStatus.FULFILLED);
                reservationRepository.save(readyRes);
                loan.setStockRef(readyRes.getStockRef());
                loan.setStatus(LoanStatus.ACTIVE);
                return new PreparedLoan(loanRepository.save(loan), true);
            }
        }

        loan.setStockRef(UUID.randomUUID().toString());
        loan.setStatus(LoanStatus.PENDING);
        return new PreparedLoan(loanRepository.save(loan), false);
    }

    @Transactional
    public Loan updateLoanStatus(Long loanId, LoanStatus status) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "LOAN_NOT_FOUND",
                        "Loan not found with id " + loanId));
        loan.setStatus(status);
        return loanRepository.save(loan);
    }

    @Transactional
    public ReturnOutcome processReturnTransaction(Long loanId) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "LOAN_NOT_FOUND",
                        "Loan not found with id " + loanId));

        if (loan.getStatus() == LoanStatus.RETURNED) {
            throw new ApiException(HttpStatus.CONFLICT, "LOAN_ALREADY_RETURNED",
                    "Loan " + loanId + " has already been returned");
        }
        if (loan.getStatus() != LoanStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_LOAN_STATE",
                    "Only ACTIVE loans can be returned (current status: " + loan.getStatus() + ")");
        }

        LocalDate returnDate = LocalDate.now();
        int daysLate = (int) Math.max(0, ChronoUnit.DAYS.between(loan.getDueDate(), returnDate));
        BigDecimal fineAmount = daysLate > 0
                ? rules.getFinePerDay().multiply(BigDecimal.valueOf(daysLate))
                : BigDecimal.ZERO;

        loan.setReturnedAt(returnDate);
        loan.setStatus(LoanStatus.RETURNED);
        loan.setFineSynced(daysLate == 0);

        Optional<Reservation> waitingOpt = reservationRepository
                .findFirstByBookIdAndStatusOrderByCreatedAtAsc(loan.getBookId(), ReservationStatus.WAITING);

        Reservation promoted = null;
        boolean shouldReleaseStock = true;
        if (waitingOpt.isPresent()) {
            promoted = waitingOpt.get();
            promoted.setStatus(ReservationStatus.READY);
            promoted.setStockRef(loan.getStockRef());
            promoted.setExpiresAt(Instant.now().plus(rules.getReservationHoldDays(), ChronoUnit.DAYS));
            reservationRepository.save(promoted);

            // Held copy stays reserved for the waiting member rather than returning to general stock
            loan.setStockSynced(true);
            shouldReleaseStock = false;
        } else {
            loan.setStockSynced(false);
        }

        Loan savedLoan = loanRepository.save(loan);
        return new ReturnOutcome(savedLoan, shouldReleaseStock, promoted, daysLate, fineAmount);
    }

    @Transactional
    public void markStockSynced(Long loanId) {
        loanRepository.findById(loanId).ifPresent(loan -> {
            loan.setStockSynced(true);
            loanRepository.save(loan);
        });
    }

    @Transactional
    public void markFineSynced(Long loanId) {
        loanRepository.findById(loanId).ifPresent(loan -> {
            loan.setFineSynced(true);
            loanRepository.save(loan);
        });
    }
}
