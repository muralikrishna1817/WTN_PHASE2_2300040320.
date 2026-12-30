package com.library.borrow.repository;

import com.library.borrow.entity.Reservation;
import com.library.borrow.entity.ReservationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    boolean existsByMemberIdAndBookIdAndStatusIn(Long memberId, Long bookId, Collection<ReservationStatus> statuses);

    boolean existsByBookIdAndStatus(Long bookId, ReservationStatus status);

    Optional<Reservation> findFirstByMemberIdAndBookIdAndStatusOrderByCreatedAtAsc(
            Long memberId, Long bookId, ReservationStatus status);

    Optional<Reservation> findFirstByBookIdAndStatusOrderByCreatedAtAsc(
            Long bookId, ReservationStatus status);

    Page<Reservation> findByMemberId(Long memberId, Pageable pageable);

    @Query("""
            SELECT r FROM Reservation r
            WHERE (:status IS NULL OR r.status = :status)
              AND (:bookId IS NULL OR r.bookId = :bookId)
            """)
    Page<Reservation> findFiltered(
            @Param("status") ReservationStatus status,
            @Param("bookId") Long bookId,
            Pageable pageable);

    List<Reservation> findByStatusAndExpiresAtBefore(ReservationStatus status, Instant now);

    long countByStatusIn(Collection<ReservationStatus> statuses);
}
