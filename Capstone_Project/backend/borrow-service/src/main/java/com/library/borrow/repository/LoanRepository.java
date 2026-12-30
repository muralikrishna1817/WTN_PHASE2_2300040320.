package com.library.borrow.repository;

import com.library.borrow.entity.Loan;
import com.library.borrow.entity.LoanStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    long countByMemberIdAndStatusIn(Long memberId, Collection<LoanStatus> statuses);

    boolean existsByMemberIdAndBookIdAndStatusIn(Long memberId, Long bookId, Collection<LoanStatus> statuses);

    Page<Loan> findByMemberId(Long memberId, Pageable pageable);

    @Query("""
            SELECT l FROM Loan l
            WHERE (:status IS NULL OR l.status = :status)
              AND (:memberId IS NULL OR l.memberId = :memberId)
              AND (:bookId IS NULL OR l.bookId = :bookId)
            """)
    Page<Loan> findFiltered(
            @Param("status") LoanStatus status,
            @Param("memberId") Long memberId,
            @Param("bookId") Long bookId,
            Pageable pageable);

    List<Loan> findByStatus(LoanStatus status);

    List<Loan> findByStatusAndStockSyncedFalse(LoanStatus status);

    List<Loan> findByStatusAndFineSyncedFalse(LoanStatus status);

    long countByStatus(LoanStatus status);

    long countByStatusAndDueDateBefore(LoanStatus status, LocalDate date);
}
