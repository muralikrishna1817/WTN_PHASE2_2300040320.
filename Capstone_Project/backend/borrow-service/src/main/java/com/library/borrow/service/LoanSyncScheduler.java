package com.library.borrow.service;

import com.library.borrow.client.ClientDtos;
import com.library.borrow.config.LibraryRulesProperties;
import com.library.borrow.entity.Loan;
import com.library.borrow.entity.LoanStatus;
import com.library.borrow.exception.ApiException;
import com.library.borrow.repository.LoanRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Component
public class LoanSyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(LoanSyncScheduler.class);

    private final LoanRepository loanRepository;
    private final LoanTransactionHelper txHelper;
    private final ReservationService reservationService;
    private final RemoteServiceGateway remote;
    private final LibraryRulesProperties rules;

    public LoanSyncScheduler(
            LoanRepository loanRepository,
            LoanTransactionHelper txHelper,
            ReservationService reservationService,
            RemoteServiceGateway remote,
            LibraryRulesProperties rules) {
        this.loanRepository = loanRepository;
        this.txHelper = txHelper;
        this.reservationService = reservationService;
        this.remote = remote;
        this.rules = rules;
    }

    @Scheduled(fixedDelayString = "${library.sync-interval-ms:30000}")
    public void syncPendingAndExpiredState() {
        retryPendingLoans();
        retryStockReleases();
        retryFineCreations();
        reservationService.expireReadyReservations();
    }

    public void retryPendingLoans() {
        List<Loan> pendingLoans = loanRepository.findByStatus(LoanStatus.PENDING);
        for (Loan loan : pendingLoans) {
            try {
                remote.holdStock(loan.getStockRef(), loan.getBookId());
                txHelper.updateLoanStatus(loan.getId(), LoanStatus.ACTIVE);
                remote.notifyMember(
                        loan.getMemberId(),
                        "LOAN_ISSUED",
                        "Book \"" + loan.getBookTitle() + "\" issued. Due on " + loan.getDueDate() + ".",
                        "loan-issued-" + loan.getId()
                );
            } catch (ApiException ex) {
                if ("OUT_OF_STOCK".equals(ex.getCode()) || "BOOK_NOT_FOUND".equals(ex.getCode())) {
                    txHelper.updateLoanStatus(loan.getId(), LoanStatus.FAILED);
                } else {
                    log.debug("Pending loan {} retry deferred: {}", loan.getId(), ex.getMessage());
                }
            }
        }
    }

    public void retryStockReleases() {
        List<Loan> unsynced = loanRepository.findByStatusAndStockSyncedFalse(LoanStatus.RETURNED);
        for (Loan loan : unsynced) {
            try {
                remote.releaseStock(loan.getStockRef());
                txHelper.markStockSynced(loan.getId());
            } catch (ApiException ex) {
                log.debug("Stock release retry deferred for loan {}: {}", loan.getId(), ex.getMessage());
            }
        }
    }

    public void retryFineCreations() {
        List<Loan> unsyncedFines = loanRepository.findByStatusAndFineSyncedFalse(LoanStatus.RETURNED);
        for (Loan loan : unsyncedFines) {
            if (loan.getReturnedAt() == null || !loan.getReturnedAt().isAfter(loan.getDueDate())) {
                txHelper.markFineSynced(loan.getId());
                continue;
            }
            int daysLate = (int) ChronoUnit.DAYS.between(loan.getDueDate(), loan.getReturnedAt());
            BigDecimal amount = rules.getFinePerDay().multiply(BigDecimal.valueOf(daysLate));
            try {
                remote.createFine(new ClientDtos.CreateFineRequestDto(
                        loan.getId(),
                        loan.getMemberId(),
                        loan.getMemberEmail(),
                        loan.getBookTitle(),
                        daysLate,
                        amount
                ));
                txHelper.markFineSynced(loan.getId());
            } catch (ApiException ex) {
                log.debug("Fine sync retry deferred for loan {}: {}", loan.getId(), ex.getMessage());
            }
        }
    }
}
