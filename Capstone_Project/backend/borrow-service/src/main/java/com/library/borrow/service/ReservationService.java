package com.library.borrow.service;

import com.library.borrow.client.ClientDtos;
import com.library.borrow.config.LibraryRulesProperties;
import com.library.borrow.dto.PagedResponse;
import com.library.borrow.dto.ReservationResponse;
import com.library.borrow.entity.LoanStatus;
import com.library.borrow.entity.Reservation;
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

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

@Service
public class ReservationService {

    private static final Logger log = LoggerFactory.getLogger(ReservationService.class);

    private final ReservationRepository reservationRepository;
    private final LoanRepository loanRepository;
    private final RemoteServiceGateway remote;
    private final LibraryRulesProperties rules;

    public ReservationService(
            ReservationRepository reservationRepository,
            LoanRepository loanRepository,
            RemoteServiceGateway remote,
            LibraryRulesProperties rules) {
        this.reservationRepository = reservationRepository;
        this.loanRepository = loanRepository;
        this.remote = remote;
        this.rules = rules;
    }

    @Transactional
    public ReservationResponse createReservation(Long memberId, String memberEmail, Long bookId) {
        ClientDtos.BookInfoDto book = remote.getBookInfo(bookId);
        if (!book.active()) {
            throw new ApiException(HttpStatus.CONFLICT, "BOOK_INACTIVE",
                    "Inactive books cannot be reserved");
        }
        if (book.availableCopies() > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "BOOK_AVAILABLE_NO_RESERVATION",
                    "Book has available copies (" + book.availableCopies() + "); borrow directly instead of reserving");
        }

        if (loanRepository.existsByMemberIdAndBookIdAndStatusIn(
                memberId, bookId, List.of(LoanStatus.ACTIVE, LoanStatus.PENDING))) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_BORROWED",
                    "You already have an active loan for this book");
        }

        if (reservationRepository.existsByMemberIdAndBookIdAndStatusIn(
                memberId, bookId, List.of(ReservationStatus.WAITING, ReservationStatus.READY))) {
            throw new ApiException(HttpStatus.CONFLICT, "DUPLICATE_RESERVATION",
                    "You already have an active reservation for this book");
        }

        Reservation reservation = new Reservation();
        reservation.setMemberId(memberId);
        reservation.setBookId(bookId);
        reservation.setMemberEmail(memberEmail);
        reservation.setBookTitle(book.title());
        reservation.setStatus(ReservationStatus.WAITING);

        return ReservationResponse.from(reservationRepository.save(reservation));
    }

    @Transactional
    public void cancelReservation(Long reservationId, Long memberId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "RESERVATION_NOT_FOUND",
                        "Reservation not found with id " + reservationId));

        if (!reservation.getMemberId().equals(memberId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "You can only cancel your own reservations");
        }

        if (reservation.getStatus() != ReservationStatus.WAITING
                && reservation.getStatus() != ReservationStatus.READY) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_RESERVATION_STATE",
                    "Reservation cannot be cancelled in status " + reservation.getStatus());
        }

        String heldStockRef = reservation.getStatus() == ReservationStatus.READY ? reservation.getStockRef() : null;
        reservation.setStatus(ReservationStatus.CANCELLED);
        reservationRepository.save(reservation);

        if (heldStockRef != null) {
            reassignOrReleaseHeldCopy(reservation.getBookId(), heldStockRef);
        }
    }

    @Transactional(readOnly = true)
    public PagedResponse<ReservationResponse> getMyReservations(Long memberId, Pageable pageable) {
        Page<ReservationResponse> page = reservationRepository.findByMemberId(memberId, pageable)
                .map(ReservationResponse::from);
        return PagedResponse.from(page);
    }

    @Transactional(readOnly = true)
    public PagedResponse<ReservationResponse> listReservations(
            ReservationStatus status, Long bookId, Pageable pageable) {
        Page<ReservationResponse> page = reservationRepository.findFiltered(status, bookId, pageable)
                .map(ReservationResponse::from);
        return PagedResponse.from(page);
    }

    @Transactional
    public void expireReadyReservations() {
        List<Reservation> expired = reservationRepository
                .findByStatusAndExpiresAtBefore(ReservationStatus.READY, Instant.now());
        for (Reservation res : expired) {
            res.setStatus(ReservationStatus.EXPIRED);
            reservationRepository.save(res);
            if (res.getStockRef() != null) {
                reassignOrReleaseHeldCopy(res.getBookId(), res.getStockRef());
            }
        }
    }

    private void reassignOrReleaseHeldCopy(Long bookId, String stockRef) {
        Optional<Reservation> nextWaiting = reservationRepository
                .findFirstByBookIdAndStatusOrderByCreatedAtAsc(bookId, ReservationStatus.WAITING);
        if (nextWaiting.isPresent()) {
            Reservation next = nextWaiting.get();
            next.setStatus(ReservationStatus.READY);
            next.setStockRef(stockRef);
            next.setExpiresAt(Instant.now().plus(rules.getReservationHoldDays(), ChronoUnit.DAYS));
            reservationRepository.save(next);
            remote.notifyMember(
                    next.getMemberId(),
                    "RESERVATION_READY",
                    "Reserved book \"" + next.getBookTitle() + "\" is now READY for pickup.",
                    "reservation-ready-" + next.getId()
            );
        } else {
            try {
                remote.releaseStock(stockRef);
            } catch (ApiException ex) {
                log.warn("Failed to release stockRef={} after reservation expiry/cancel: {}", stockRef, ex.getMessage());
            }
        }
    }
}
